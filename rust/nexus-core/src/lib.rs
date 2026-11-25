mod graph;
mod itinerary;
mod types;
use graph::NavGraph;
use std::sync::{Arc, RwLock};
pub use types::*;

uniffi::setup_scaffolding!();

/// Queries take an immutable snapshot so replacing a venue never splits a route across graphs.
#[derive(uniffi::Object, Default)]
pub struct RouteCore {
    graph: RwLock<Arc<NavGraph>>,
}

impl RouteCore {
    fn snapshot(&self) -> Arc<NavGraph> {
        Arc::clone(&self.graph.read().unwrap())
    }
}

#[uniffi::export]
impl RouteCore {
    #[uniffi::constructor]
    pub fn new() -> Arc<Self> {
        Arc::new(Self::default())
    }

    pub fn load(&self, nodes: Vec<NavNode>, edges: Vec<NavEdge>) -> Result<(), RoutingError> {
        let graph = NavGraph::build(nodes, edges)?;
        *self.graph.write().unwrap() = Arc::new(graph);
        Ok(())
    }

    pub fn nearest_node(&self, x: f32, y: f32, level: u8) -> Option<u32> {
        self.snapshot().nearest_node(x, y, level)
    }

    pub fn shortest_path(&self, from: u32, to: u32, options: RouteOptions) -> Option<RoutePath> {
        self.snapshot().shortest_path(from, to, options.step_free)
    }

    pub fn plan_tour(&self, request: TourRequest) -> Result<TourPlan, RoutingError> {
        validate_speed(request.walk_speed_m_per_min)?;
        Ok(itinerary::plan_tour(&self.snapshot(), &request))
    }

    pub fn detect_conflicts(
        &self,
        items: Vec<TimedItem>,
        walk_speed_m_per_min: f32,
        min_transfer_min: i32,
    ) -> Result<Vec<ScheduleConflict>, RoutingError> {
        validate_speed(walk_speed_m_per_min)?;
        Ok(itinerary::detect_conflicts(
            &self.snapshot(),
            items,
            walk_speed_m_per_min,
            min_transfer_min,
        ))
    }
}

fn validate_speed(speed: f32) -> Result<(), RoutingError> {
    if speed.is_finite() && speed > 0.0 {
        Ok(())
    } else {
        Err(RoutingError::InvalidInput {
            reason: "Walking speed must be finite and positive".into(),
        })
    }
}
