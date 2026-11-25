use std::collections::HashMap;

#[derive(Debug, thiserror::Error, uniffi::Error)]
pub enum RoutingError {
    #[error("{reason}")]
    InvalidInput { reason: String },
}

#[derive(Clone, Copy, PartialEq, Eq, uniffi::Enum)]
pub enum NavNodeKind {
    Walkway,
    Door,
    Elevator,
    Escalator,
    Stairs,
}

#[derive(Clone, Copy, uniffi::Record)]
pub struct NavNode {
    pub id: u32,
    pub x: f32,
    pub y: f32,
    pub level: u8,
    pub kind: NavNodeKind,
}

#[derive(uniffi::Record)]
pub struct NavEdge {
    pub a: u32,
    pub b: u32,
    pub step_free: bool,
}

#[derive(Clone, Copy, Default, uniffi::Record)]
pub struct RouteOptions {
    pub step_free: bool,
}

#[derive(Debug, PartialEq, uniffi::Record)]
pub struct RoutePoint {
    pub x: f32,
    pub y: f32,
    pub level: u8,
}

#[derive(Debug, uniffi::Record)]
pub struct RoutePath {
    pub node_ids: Vec<u32>,
    pub points: Vec<RoutePoint>,
    pub length_m: f32,
}

#[derive(Clone, uniffi::Record)]
pub struct TourStop {
    pub id: String,
    pub node_id: u32,
    pub dwell_min: i32,
    pub fixed_start_min: Option<i32>,
    pub fixed_end_min: Option<i32>,
}

#[derive(uniffi::Record)]
pub struct TourRequest {
    pub start_node_id: u32,
    pub stops: Vec<TourStop>,
    pub start_time_min: i32,
    pub walk_speed_m_per_min: f32,
    pub optimize_order: bool,
    pub options: RouteOptions,
}

#[derive(uniffi::Record)]
pub struct TourLeg {
    pub from_id: Option<String>,
    pub to_id: String,
    pub path: RoutePath,
    pub walk_min: f32,
}

#[derive(Debug, PartialEq, Eq, uniffi::Enum)]
pub enum TourIssueKind {
    LateArrival,
    Unreachable,
}

#[derive(Debug, uniffi::Record)]
pub struct TourIssue {
    pub stop_id: String,
    pub kind: TourIssueKind,
    pub minutes: i32,
}

#[derive(Default, uniffi::Record)]
pub struct TourPlan {
    pub ordered_stop_ids: Vec<String>,
    pub legs: Vec<TourLeg>,
    pub arrival_min: HashMap<String, i32>,
    pub total_length_m: f32,
    pub total_walk_min: f32,
    pub issues: Vec<TourIssue>,
}

#[derive(uniffi::Record)]
pub struct TimedItem {
    pub id: String,
    pub start_min: i32,
    pub end_min: i32,
    pub node_id: Option<u32>,
}

#[derive(Debug, PartialEq, Eq, uniffi::Enum)]
pub enum ConflictKind {
    Overlap,
    TightTransfer,
}

#[derive(Debug, uniffi::Record)]
pub struct ScheduleConflict {
    pub first_id: String,
    pub second_id: String,
    pub kind: ConflictKind,
    pub minutes: i32,
}
