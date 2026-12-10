use serde::{Deserialize, Serialize};

#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(default)]
pub struct Config {
    pub listen_port: u16,
    pub display_enabled: bool,
    pub input_enabled: bool,
    pub dashboard_enabled: bool,
    pub log_level: String,
}

impl Default for Config {
    fn default() -> Self {
        Self {
            listen_port: 7437,
            display_enabled: true,
            input_enabled: true,
            dashboard_enabled: true,
            log_level: "info".into(),
        }
    }
}
