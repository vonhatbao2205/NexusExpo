use crate::graph::{NavGraph, SearchTree};
use crate::*;
use std::collections::HashMap;

// Ignore sub-microsecond roundoff accumulated across fractional walking legs.
const MINUTE_EPSILON: f64 = 1e-9;

fn arrival_minute(time: f64) -> f64 {
    (time - MINUTE_EPSILON).ceil()
}

struct Routes<'g> {
    graph: &'g NavGraph,
    trees: HashMap<u32, SearchTree>,
}

impl Routes<'_> {
    fn distance(&self, from: u32, to: u32) -> f64 {
        self.trees[&from].distance(self.graph, to)
    }
}

fn departure(stop: &TourStop, arrival: f64) -> f64 {
    let dwell = f64::from(stop.dwell_min.max(0));
    match stop.fixed_start_min {
        None => arrival + dwell,
        Some(start) => {
            let start = f64::from(start);
            let end = stop.fixed_end_min.map_or(start + dwell, f64::from);
            arrival.max(start).max(end)
        }
    }
}

// Each segment owns the flexible visits preceding its anchor, or the open tail.
struct Segment<'a> {
    start: u32,
    anchor: Option<&'a TourStop>,
    visits: Vec<&'a TourStop>,
    slack: f64,
}

impl Segment<'_> {
    fn before(&self, index: usize) -> u32 {
        if index == 0 {
            self.start
        } else {
            self.visits[index - 1].node_id
        }
    }

    fn after(&self, index: usize) -> Option<u32> {
        self.visits
            .get(index)
            .copied()
            .or(self.anchor)
            .map(|s| s.node_id)
    }

    fn improve(&mut self, routes: &Routes<'_>) {
        // Undirected distances make interior edges cancel on a reversal.
        loop {
            let mut best = None;
            let mut saving = 1e-8;
            for i in 0..self.visits.len() {
                for j in i + 1..self.visits.len() {
                    let (left, first, last) = (
                        self.before(i),
                        self.visits[i].node_id,
                        self.visits[j].node_id,
                    );
                    let gain = routes.distance(left, first) - routes.distance(left, last)
                        + self.after(j + 1).map_or(0.0, |right| {
                            routes.distance(last, right) - routes.distance(first, right)
                        });
                    if gain > saving {
                        saving = gain;
                        best = Some((i, j));
                    }
                }
            }
            let Some((i, j)) = best else {
                break;
            };
            self.visits[i..=j].reverse();
        }
    }
}

struct Insertion {
    extra_length: f64,
    segment: usize,
    pending: usize,
    position: usize,
    minutes: f64,
}

fn optimize<'a>(request: &'a TourRequest, routes: &Routes<'_>) -> Vec<&'a TourStop> {
    let mut anchors: Vec<_> = request
        .stops
        .iter()
        .filter(|s| s.fixed_start_min.is_some())
        .collect();
    anchors.sort_by_key(|s| s.fixed_start_min);
    let mut segments = Vec::new();
    let mut node = request.start_node_id;
    let mut time = f64::from(request.start_time_min);
    let speed = f64::from(request.walk_speed_m_per_min);
    for anchor in anchors {
        let arrival = time + routes.distance(node, anchor.node_id) / speed;
        segments.push(Segment {
            start: node,
            anchor: Some(anchor),
            visits: Vec::new(),
            slack: f64::from(anchor.fixed_start_min.unwrap()) - arrival,
        });
        if arrival.is_finite() {
            node = anchor.node_id;
            time = departure(anchor, arrival);
        }
    }
    segments.push(Segment {
        start: node,
        anchor: None,
        visits: Vec::new(),
        slack: f64::INFINITY,
    });
    let (mut pending, unreachable): (Vec<_>, Vec<_>) = request
        .stops
        .iter()
        .filter(|s| s.fixed_start_min.is_none())
        .partition(|s| {
            routes
                .distance(request.start_node_id, s.node_id)
                .is_finite()
        });

    while !pending.is_empty() {
        let mut choice: Option<Insertion> = None;
        for (segment, seg) in segments.iter().enumerate() {
            // Fill feasible anchored gaps first. The tail absorbs the remaining stops.
            if seg.anchor.is_none() && choice.is_some() {
                break;
            }
            if seg.slack < -MINUTE_EPSILON {
                continue;
            }
            for (pending_index, stop) in pending.iter().enumerate() {
                for at in 0..=seg.visits.len() {
                    let left = seg.before(at);
                    let extra = (routes.distance(left, stop.node_id)
                        + seg.after(at).map_or(0.0, |right| {
                            routes.distance(stop.node_id, right) - routes.distance(left, right)
                        }))
                    .max(0.0);
                    let minutes = extra / speed + f64::from(stop.dwell_min.max(0));
                    if minutes <= seg.slack + MINUTE_EPSILON
                        && choice.as_ref().is_none_or(|best| extra < best.extra_length)
                    {
                        choice = Some(Insertion {
                            extra_length: extra,
                            segment,
                            pending: pending_index,
                            position: at,
                            minutes,
                        });
                    }
                }
            }
        }
        let insertion = choice.expect("reachable stops fit in the open tail");
        let segment = &mut segments[insertion.segment];
        segment
            .visits
            .insert(insertion.position, pending.remove(insertion.pending));
        segment.slack -= insertion.minutes;
    }

    let mut ordered = Vec::with_capacity(request.stops.len());
    for mut seg in segments {
        seg.improve(routes);
        ordered.extend(seg.visits);
        ordered.extend(seg.anchor);
    }
    ordered.extend(unreachable);
    ordered
}

pub(crate) fn plan_tour(graph: &NavGraph, request: &TourRequest) -> TourPlan {
    let mut routes = Routes {
        graph,
        trees: HashMap::new(),
    };
    for id in std::iter::once(request.start_node_id).chain(request.stops.iter().map(|s| s.node_id))
    {
        routes
            .trees
            .entry(id)
            .or_insert_with(|| graph.search(id, None, request.options.step_free));
    }
    let ordered = if request.optimize_order {
        optimize(request, &routes)
    } else {
        request.stops.iter().collect()
    };
    let mut plan = TourPlan::default();
    let mut time = f64::from(request.start_time_min);
    let mut node = request.start_node_id;
    let mut previous = None;
    let mut length = 0.0;
    let speed = f64::from(request.walk_speed_m_per_min);
    for stop in ordered {
        plan.ordered_stop_ids.push(stop.id.clone());
        let Some(path) = routes.trees[&node].path(graph, stop.node_id) else {
            plan.issues.push(TourIssue {
                stop_id: stop.id.clone(),
                kind: TourIssueKind::Unreachable,
                minutes: 0,
            });
            continue;
        };
        let distance = routes.distance(node, stop.node_id);
        let walk = distance / speed;
        length += distance;
        time += walk;
        let arrival = arrival_minute(time);
        plan.arrival_min.insert(stop.id.clone(), arrival as i32);
        if let Some(start) = stop.fixed_start_min {
            if arrival > f64::from(start) {
                plan.issues.push(TourIssue {
                    stop_id: stop.id.clone(),
                    kind: TourIssueKind::LateArrival,
                    minutes: (arrival - f64::from(start)) as i32,
                });
            }
        }
        plan.legs.push(TourLeg {
            from_id: previous,
            to_id: stop.id.clone(),
            path,
            walk_min: walk as f32,
        });
        time = departure(stop, time);
        previous = Some(stop.id.clone());
        node = stop.node_id;
    }
    plan.total_length_m = length as f32;
    plan.total_walk_min = (length / speed) as f32;
    plan
}

pub(crate) fn detect_conflicts(
    graph: &NavGraph,
    mut items: Vec<TimedItem>,
    speed: f32,
    minimum: i32,
) -> Vec<ScheduleConflict> {
    items.sort_by_key(|item| item.start_min);
    let mut conflicts = Vec::new();
    let mut trees = HashMap::new();
    for (i, first) in items.iter().enumerate() {
        for second in &items[i + 1..] {
            if second.start_min >= first.end_min {
                break;
            }
            let overlap = first
                .end_min
                .min(second.end_min)
                .saturating_sub(second.start_min);
            if overlap > 0 {
                conflicts.push(ScheduleConflict {
                    first_id: first.id.clone(),
                    second_id: second.id.clone(),
                    kind: ConflictKind::Overlap,
                    minutes: overlap,
                });
            }
        }
        let Some(second) = items.get(i + 1) else {
            break;
        };
        let gap = f64::from(second.start_min) - f64::from(first.end_min);
        if gap < 0.0 {
            continue;
        }
        let walk = match (first.node_id, second.node_id) {
            (Some(a), Some(b)) => {
                trees
                    .entry(a)
                    .or_insert_with(|| graph.search(a, None, false))
                    .distance(graph, b)
                    / f64::from(speed)
            }
            _ => 0.0,
        };
        let shortfall = arrival_minute(walk.max(f64::from(minimum)) - gap);
        if shortfall > 0.0 {
            conflicts.push(ScheduleConflict {
                first_id: first.id.clone(),
                second_id: second.id.clone(),
                kind: ConflictKind::TightTransfer,
                minutes: shortfall as i32,
            });
        }
    }
    conflicts
}
