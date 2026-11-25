use crate::{NavEdge, NavNode, NavNodeKind, RoutePath, RoutePoint, RoutingError};
use std::cmp::Ordering;
use std::collections::{BTreeMap, BinaryHeap, HashMap};

// Ordered occupied cells allow bounded range queries even far outside a sparse venue.
type GridRows = BTreeMap<i32, BTreeMap<i32, Vec<usize>>>;
const CELL_SIZE: f64 = 16.0;

fn cell(value: f64) -> i32 {
    (value / CELL_SIZE).floor() as i32
}

fn nearby<T>(map: &BTreeMap<i32, T>, key: i32) -> &T {
    map.range(key..)
        .next()
        .or_else(|| map.last_key_value())
        .unwrap()
        .1
}

#[derive(Default)]
pub(crate) struct NavGraph {
    nodes: Vec<NavNode>,
    indices: HashMap<u32, usize>,
    edges: Vec<Vec<Link>>,
    grid: HashMap<u8, GridRows>,
    heuristic_scale: f64,
}

#[derive(Clone, Copy)]
struct Link {
    to: usize,
    cost: f64,
    step_free: bool,
}

fn horizontal(a: &NavNode, b: &NavNode) -> f64 {
    (f64::from(a.x) - f64::from(b.x)).hypot(f64::from(a.y) - f64::from(b.y))
}

fn connector(a: NavNodeKind, b: NavNodeKind) -> f64 {
    if [a, b].contains(&NavNodeKind::Elevator) {
        25.0
    } else if [a, b].contains(&NavNodeKind::Escalator) {
        15.0
    } else {
        20.0
    }
}

impl NavGraph {
    pub(crate) fn build(nodes: Vec<NavNode>, edges: Vec<NavEdge>) -> Result<Self, RoutingError> {
        let mut graph = Self {
            edges: vec![Vec::new(); nodes.len()],
            nodes,
            heuristic_scale: 1.0,
            ..Self::default()
        };
        for (i, node) in graph.nodes.iter().enumerate() {
            if !node.x.is_finite()
                || !node.y.is_finite()
                || graph.indices.insert(node.id, i).is_some()
            {
                return Err(RoutingError::InvalidInput {
                    reason: format!("Invalid or duplicate node {}", node.id),
                });
            }
            graph
                .grid
                .entry(node.level)
                .or_default()
                .entry(cell(node.y.into()))
                .or_default()
                .entry(cell(node.x.into()))
                .or_default()
                .push(i);
        }
        for edge in edges {
            let (Some(&a), Some(&b)) = (graph.indices.get(&edge.a), graph.indices.get(&edge.b))
            else {
                return Err(RoutingError::InvalidInput {
                    reason: format!("Unknown endpoint on edge {}–{}", edge.a, edge.b),
                });
            };
            let (left, right) = (&graph.nodes[a], &graph.nodes[b]);
            let span = horizontal(left, right);
            let cost = if left.level == right.level {
                span
            } else {
                connector(left.kind, right.kind)
            };
            // An offset lift can bridge a long horizontal span for just 25 metres.
            // This scale bounds planar displacement by cost on every edge.
            if span > cost {
                graph.heuristic_scale = graph.heuristic_scale.min(cost / span);
            }
            graph.edges[a].push(Link {
                to: b,
                cost,
                step_free: edge.step_free,
            });
            graph.edges[b].push(Link {
                to: a,
                cost,
                step_free: edge.step_free,
            });
        }
        Ok(graph)
    }

    pub(crate) fn nearest_node(&self, x: f32, y: f32, level: u8) -> Option<u32> {
        if !x.is_finite() || !y.is_finite() {
            return None;
        }
        let rows = self.grid.get(&level)?;
        let (x, y) = (f64::from(x), f64::from(y));
        let distance = |n: &NavNode| (x - f64::from(n.x)).hypot(y - f64::from(n.y));
        let seed = &self.nodes[nearby(nearby(rows, cell(y)), cell(x))[0]];
        let mut best = (distance(seed), seed.id);
        for cols in rows
            .range(cell(y - best.0)..=cell(y + best.0))
            .map(|(_, cols)| cols)
        {
            for &index in cols
                .range(cell(x - best.0)..=cell(x + best.0))
                .flat_map(|(_, ids)| ids)
            {
                let node = &self.nodes[index];
                let candidate = (distance(node), node.id);
                if candidate < best {
                    best = candidate;
                }
            }
        }
        Some(best.1)
    }

    pub(crate) fn shortest_path(&self, from: u32, to: u32, step_free: bool) -> Option<RoutePath> {
        let target = *self.indices.get(&to)?;
        self.search(from, Some(target), step_free).path(self, to)
    }

    pub(crate) fn search(&self, from: u32, target: Option<usize>, step_free: bool) -> SearchTree {
        let mut tree = SearchTree {
            distances: vec![f64::INFINITY; self.nodes.len()],
            parents: vec![None; self.nodes.len()],
        };
        let Some(&start) = self.indices.get(&from) else {
            return tree;
        };
        tree.distances[start] = 0.0;
        let mut queue = BinaryHeap::from([Entry {
            node: start,
            distance: 0.0,
            estimate: 0.0,
        }]);
        while let Some(entry) = queue.pop() {
            if entry.distance > tree.distances[entry.node] {
                continue;
            }
            if Some(entry.node) == target {
                break;
            }
            for edge in &self.edges[entry.node] {
                if step_free && !edge.step_free {
                    continue;
                }
                let distance = entry.distance + edge.cost;
                if distance < tree.distances[edge.to] {
                    tree.distances[edge.to] = distance;
                    tree.parents[edge.to] = Some(entry.node);
                    let heuristic = target.map_or(0.0, |end| {
                        horizontal(&self.nodes[edge.to], &self.nodes[end]) * self.heuristic_scale
                    });
                    queue.push(Entry {
                        node: edge.to,
                        distance,
                        estimate: distance + heuristic,
                    });
                }
            }
        }
        tree
    }
}

struct Entry {
    node: usize,
    distance: f64,
    estimate: f64,
}
impl Ord for Entry {
    fn cmp(&self, other: &Self) -> Ordering {
        other
            .estimate
            .total_cmp(&self.estimate)
            .then_with(|| other.node.cmp(&self.node))
    }
}
impl PartialOrd for Entry {
    fn partial_cmp(&self, other: &Self) -> Option<Ordering> {
        Some(self.cmp(other))
    }
}
impl PartialEq for Entry {
    fn eq(&self, other: &Self) -> bool {
        self.cmp(other).is_eq()
    }
}
impl Eq for Entry {}

pub(crate) struct SearchTree {
    distances: Vec<f64>,
    parents: Vec<Option<usize>>,
}

impl SearchTree {
    pub(crate) fn distance(&self, graph: &NavGraph, to: u32) -> f64 {
        graph
            .indices
            .get(&to)
            .map_or(f64::INFINITY, |&end| self.distances[end])
    }

    pub(crate) fn path(&self, graph: &NavGraph, to: u32) -> Option<RoutePath> {
        let length = self.distance(graph, to);
        if !length.is_finite() {
            return None;
        }
        let mut ids = Vec::new();
        let mut points = Vec::new();
        let mut next = Some(graph.indices[&to]);
        while let Some(index) = next {
            let node = &graph.nodes[index];
            ids.push(node.id);
            points.push(RoutePoint {
                x: node.x,
                y: node.y,
                level: node.level,
            });
            next = self.parents[index];
        }
        ids.reverse();
        points.reverse();
        Some(RoutePath {
            node_ids: ids,
            points,
            length_m: length as f32,
        })
    }
}
