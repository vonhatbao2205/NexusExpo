use nexus_core::*;
use std::sync::Arc;

fn node(id: u32, x: f32, y: f32) -> NavNode {
    NavNode {
        id,
        x,
        y,
        level: 0,
        kind: NavNodeKind::Walkway,
    }
}
fn edge(a: u32, b: u32, step_free: bool) -> NavEdge {
    NavEdge { a, b, step_free }
}
fn engine(nodes: Vec<NavNode>, edges: Vec<NavEdge>) -> Arc<RouteCore> {
    let core = RouteCore::new();
    core.load(nodes, edges).unwrap();
    core
}
fn line() -> Arc<RouteCore> {
    engine(
        (0..6).map(|i| node(i, i as f32 * 10.0, 0.0)).collect(),
        (0..4).map(|i| edge(i, i + 1, true)).collect(),
    )
}
fn booth(id: &str, node_id: u32, dwell_min: i32) -> TourStop {
    TourStop {
        id: id.into(),
        node_id,
        dwell_min,
        fixed_start_min: None,
        fixed_end_min: None,
    }
}
fn session(id: &str, node: u32, start: i32, end: i32) -> TourStop {
    TourStop {
        fixed_start_min: Some(start),
        fixed_end_min: Some(end),
        ..booth(id, node, 0)
    }
}
fn request(stops: Vec<TourStop>) -> TourRequest {
    TourRequest {
        start_node_id: 0,
        stops,
        start_time_min: 100,
        walk_speed_m_per_min: 10.0,
        optimize_order: true,
        options: RouteOptions::default(),
    }
}
fn item(id: &str, start: i32, end: i32, node: Option<u32>) -> TimedItem {
    TimedItem {
        id: id.into(),
        start_min: start,
        end_min: end,
        node_id: node,
    }
}

#[test]
fn grid_queries_match_exhaustive_nearest_and_manhattan_paths() {
    let mut nodes = Vec::new();
    let mut edges = Vec::new();
    for row in 0..9 {
        for col in 0..12 {
            let id = row * 12 + col;
            nodes.push(node(id, col as f32 * 20.0 - 70.0, row as f32 * 20.0 - 80.0));
            if col > 0 {
                edges.push(edge(id - 1, id, true));
            }
            if row > 0 {
                edges.push(edge(id - 12, id, true));
            }
        }
    }
    let core = engine(nodes.clone(), edges);
    for x in (-115..224).step_by(7) {
        for y in (-125..150).step_by(11) {
            let expected = nodes
                .iter()
                .min_by_key(|n| ((x - n.x as i32).pow(2) + (y - n.y as i32).pow(2), n.id))
                .unwrap()
                .id;
            assert_eq!(core.nearest_node(x as f32, y as f32, 0), Some(expected));
        }
    }
    let path = core.shortest_path(107, 0, RouteOptions::default()).unwrap();
    assert_eq!(path.length_m, 380.0);
    assert_eq!(path.points.len(), 20);
    assert_eq!(path.node_ids.len(), 20);
    assert_eq!(
        path.points[0],
        RoutePoint {
            x: 150.0,
            y: 80.0,
            level: 0
        }
    );
    assert_eq!(core.nearest_node(0.0, 0.0, 1), None);
    assert_eq!(core.nearest_node(f32::NAN, 0.0, 0), None);
}

#[test]
fn connectors_accessibility_and_disconnected_nodes() {
    let mut nodes: Vec<_> = (0..6).map(|i| node(i, (i / 2 * 10) as f32, 0.0)).collect();
    for n in &mut nodes {
        n.level = (n.id % 2) as u8;
        n.kind = [
            NavNodeKind::Stairs,
            NavNodeKind::Elevator,
            NavNodeKind::Escalator,
        ][n.id as usize / 2];
    }
    nodes.push(node(10, 0.0, 0.0));
    let core = engine(
        nodes,
        vec![
            edge(0, 1, false),
            edge(2, 3, true),
            edge(4, 5, false),
            edge(0, 2, true),
            edge(1, 3, true),
        ],
    );
    let opts = RouteOptions::default();
    for (a, b, cost) in [(0, 1, 20.0), (2, 3, 25.0), (5, 4, 15.0)] {
        assert_eq!(core.shortest_path(a, b, opts).unwrap().length_m, cost);
    }
    let accessible = RouteOptions { step_free: true };
    let path = core.shortest_path(1, 0, accessible).unwrap();
    assert_eq!(path.node_ids, [1, 3, 2, 0]);
    assert_eq!(path.length_m, 45.0);
    assert_eq!(
        path.points.iter().map(|p| p.level).collect::<Vec<_>>(),
        [1, 1, 0, 0]
    );
    assert_eq!(core.nearest_node(0.0, 0.0, 1), Some(1));
    for (a, b) in [(4, 5), (0, 10), (0, 999), (999, 999)] {
        assert!(core.shortest_path(a, b, accessible).is_none());
    }
    assert_eq!(core.shortest_path(10, 10, opts).unwrap().node_ids, [10]);
    let plan = core
        .plan_tour(TourRequest {
            options: accessible,
            ..request(vec![booth("up", 1, 0)])
        })
        .unwrap();
    assert_eq!(plan.total_length_m, 45.0);
}

#[test]
fn offset_connectors_preserve_astar_optimality() {
    let mut lift = node(2, 1000.0, 0.0);
    lift.level = 1;
    lift.kind = NavNodeKind::Elevator;
    let core = engine(
        vec![node(0, 0.0, 0.0), node(1, 100.0, 0.0), lift],
        vec![edge(0, 1, true), edge(0, 2, true), edge(2, 1, true)],
    );
    assert_eq!(
        core.shortest_path(0, 1, RouteOptions::default())
            .unwrap()
            .node_ids,
        [0, 2, 1]
    );
}

#[test]
fn anchors_bound_insertion_and_waiting() {
    let plan = line()
        .plan_tour(request(vec![
            session("late", 4, 114, 120),
            booth("long", 2, 30),
            booth("first", 1, 3),
            session("early", 2, 105, 110),
            booth("middle", 3, 2),
        ]))
        .unwrap();
    assert_eq!(
        plan.ordered_stop_ids,
        ["first", "early", "middle", "late", "long"]
    );
    assert_eq!(plan.arrival_min["early"], 105);
    assert_eq!(plan.arrival_min["late"], 114);
    assert_eq!(plan.arrival_min["long"], 122);
    assert_eq!((plan.total_length_m, plan.total_walk_min), (60.0, 6.0));
    assert_eq!(plan.legs[4].path.node_ids, [4, 3, 2]);
    assert!(plan.issues.is_empty());
    let waited = line()
        .plan_tour(request(vec![
            session("early", 1, 110, 125),
            session("late", 2, 126, 130),
        ]))
        .unwrap();
    assert_eq!(waited.arrival_min["early"], 101);
    assert_eq!(waited.arrival_min["late"], 126);
}

#[test]
fn fixed_order_late_fractional_arrival_and_skipping_unreachable() {
    let mut req = request(vec![
        booth("missing", 5, 80),
        session("s", 2, 101, 110),
        booth("same", 2, 0),
        session("older", 1, 100, 101),
    ]);
    req.optimize_order = false;
    req.walk_speed_m_per_min = 15.0;
    let plan = line().plan_tour(req).unwrap();
    assert_eq!(plan.ordered_stop_ids, ["missing", "s", "same", "older"]);
    assert!(!plan.arrival_min.contains_key("missing"));
    assert_eq!(plan.arrival_min["s"], 102);
    assert_eq!(plan.issues[0].kind, TourIssueKind::Unreachable);
    assert_eq!(
        (&plan.issues[1].kind, plan.issues[1].minutes),
        (&TourIssueKind::LateArrival, 1)
    );
    assert_eq!(plan.issues[2].minutes, 11);
    assert_eq!(plan.legs[0].from_id, None);
    assert_eq!(plan.legs[1].path.node_ids, [2]);
    assert_eq!(plan.legs[2].from_id.as_deref(), Some("same"));
    assert_eq!(plan.total_walk_min, 2.0);
}

#[test]
fn two_opt_improves_the_cheapest_insertion_path() {
    let points = [(2., 0.), (0., 7.), (2., 1.), (7., 4.), (4., 3.), (0., 0.)];
    let nodes = points
        .iter()
        .enumerate()
        .map(|(i, &(x, y))| node(i as u32, x, y))
        .collect();
    let edges = (0..6)
        .flat_map(|i| (0..i).map(move |j| edge(i, j, true)))
        .collect();
    let core = engine(nodes, edges);
    let plan = core
        .plan_tour(request(
            (1..6).map(|i| booth(&i.to_string(), i, 0)).collect(),
        ))
        .unwrap();
    // Cheapest insertion alone yields 2,5,4,3,1 at 19.014 m.
    assert_eq!(plan.ordered_stop_ids, ["5", "2", "4", "3", "1"]);
    assert!((plan.total_length_m - 17.842546).abs() < 0.0001);
}

#[test]
fn conflicts_cover_nested_intervals_walking_and_missing_locations() {
    let conflicts = line()
        .detect_conflicts(
            vec![
                item("d", 22, 25, Some(0)),
                item("b", 2, 5, None),
                item("a", 0, 20, None),
                item("c", 6, 7, None),
                item("e", 27, 30, Some(4)),
                item("f", 32, 35, None),
                item("g", 38, 40, None),
            ],
            8.0,
            3,
        )
        .unwrap();
    let rows: Vec<_> = conflicts
        .iter()
        .map(|c| {
            (
                c.first_id.as_str(),
                c.second_id.as_str(),
                &c.kind,
                c.minutes,
            )
        })
        .collect();
    use ConflictKind::*;
    assert_eq!(
        rows,
        [
            ("a", "b", &Overlap, 3),
            ("a", "c", &Overlap, 1),
            ("b", "c", &TightTransfer, 2),
            ("d", "e", &TightTransfer, 3),
            ("e", "f", &TightTransfer, 1)
        ]
    );
    let disconnected = line()
        .detect_conflicts(
            vec![item("a", 0, 1, Some(0)), item("b", 20, 30, Some(5))],
            10.0,
            0,
        )
        .unwrap();
    assert_eq!(disconnected[0].minutes, i32::MAX);
}

#[test]
fn invalid_reload_preserves_snapshot_and_queries_are_thread_safe() {
    let core = line();
    assert!(core
        .load(vec![node(0, 0.0, 0.0)], vec![edge(0, 1, true)])
        .is_err());
    assert!(core
        .load(vec![node(0, 0.0, 0.0), node(0, 1.0, 1.0)], vec![])
        .is_err());
    let reader = Arc::clone(&core);
    let task = std::thread::spawn(move || {
        for _ in 0..100 {
            let path = reader.shortest_path(0, 4, RouteOptions::default()).unwrap();
            assert!(path.length_m == 40.0 || path.length_m == 4.0);
            assert_eq!(path.points.last().unwrap().x, path.length_m);
        }
    });
    for _ in 0..100 {
        core.load(
            vec![node(0, 0.0, 0.0), node(4, 4.0, 0.0)],
            vec![edge(0, 4, true)],
        )
        .unwrap();
    }
    task.join().unwrap();
    let mut bad = request(vec![]);
    bad.walk_speed_m_per_min = f32::NAN;
    assert!(core.plan_tour(bad).is_err());
    assert!(core.plan_tour(request(vec![])).unwrap().legs.is_empty());
}

#[test]
fn fractional_legs_reaching_an_exact_minute_are_on_time() {
    let core = engine(
        (0..=10).map(|i| node(i, i as f32, 0.0)).collect(),
        (0..10).map(|i| edge(i, i + 1, true)).collect(),
    );
    let mut stops: Vec<_> = (1..10).map(|i| booth(&i.to_string(), i, 0)).collect();
    stops.push(session("session", 10, 2, 3));
    let plan = core
        .plan_tour(TourRequest {
            start_time_min: 1,
            optimize_order: false,
            ..request(stops)
        })
        .unwrap();
    assert_eq!(plan.arrival_min["session"], 2);
    assert!(plan.issues.is_empty());
}
