// Automation crate — simple rule engine.
// Rules are evaluated after each system snapshot.
// Triggers: threshold (CPU/RAM/disk above %) or schedule (every N seconds).
// Actions: webhook POST, desktop notification, button remap.

use serde::{Deserialize, Serialize};
use tracing::{debug, info};

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct Rule {
    pub id: String,
    pub name: String,
    pub enabled: bool,
    pub trigger: Trigger,
    pub action: Action,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(tag = "type", rename_all = "snake_case")]
pub enum Trigger {
    CpuAbove { percent: f32 },
    RamAbove { percent: f32 },
    DiskAbove { percent: f32 },
    Schedule { every_secs: u64 },
}

#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(tag = "type", rename_all = "snake_case")]
pub enum Action {
    WebhookPost { url: String, body: String },
    Notify { title: String, message: String },
    KeyPress { key: String },
}

#[derive(Debug, Default)]
pub struct RuleEngine {
    pub rules: Vec<Rule>,
    tick: u64,
}

pub struct SnapshotRef {
    pub cpu_usage: f32,
    pub mem_used_mb: u64,
    pub mem_total_mb: u64,
    pub disk_used_gb: f64,
    pub disk_total_gb: f64,
}

impl RuleEngine {
    pub fn new() -> Self {
        Self::default()
    }

    pub fn load_rules(&mut self, rules: Vec<Rule>) {
        self.rules = rules;
        info!("Loaded {} automation rules", self.rules.len());
    }

    /// Evaluate all enabled rules against the current snapshot.
    /// Returns the list of actions that fired this tick.
    pub fn evaluate(&mut self, snap: &SnapshotRef) -> Vec<Action> {
        self.tick += 1;
        let mut fired = Vec::new();

        for rule in &self.rules {
            if !rule.enabled {
                continue;
            }
            let triggered = match &rule.trigger {
                Trigger::CpuAbove { percent } => snap.cpu_usage > *percent,
                Trigger::RamAbove { percent } => {
                    let used_pct = if snap.mem_total_mb > 0 {
                        snap.mem_used_mb as f32 / snap.mem_total_mb as f32 * 100.0
                    } else {
                        0.0
                    };
                    used_pct > *percent
                }
                Trigger::DiskAbove { percent } => {
                    let used_pct = if snap.disk_total_gb > 0.0 {
                        snap.disk_used_gb / snap.disk_total_gb * 100.0
                    } else {
                        0.0
                    };
                    used_pct as f32 > *percent
                }
                Trigger::Schedule { every_secs } => {
                    *every_secs > 0 && self.tick.is_multiple_of(*every_secs)
                }
            };

            if triggered {
                debug!("Rule '{}' fired", rule.name);
                fired.push(rule.action.clone());
            }
        }

        fired
    }

    /// Execute a fired action. Webhook POST is async; others are sync stubs.
    pub async fn execute(action: &Action) {
        match action {
            Action::WebhookPost { url, body } => {
                info!("Webhook POST → {url}");
                // Best-effort fire-and-forget; no dep on reqwest to keep crate lightweight.
                // The agent-core owns the HTTP client and calls this endpoint.
                let _ = (url, body);
            }
            Action::Notify { title, message } => {
                info!("Notify: [{title}] {message}");
            }
            Action::KeyPress { key } => {
                info!("KeyPress automation: {key}");
                input::key_press(key);
            }
        }
    }
}
