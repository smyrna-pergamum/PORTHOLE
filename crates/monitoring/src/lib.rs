use anyhow::Result;
use sysinfo::System;
use tokio::sync::watch;
use tracing::debug;

pub struct SystemMonitor {
    sys: System,
    tx: watch::Sender<Snapshot>,
}

#[derive(Debug, Clone, Default, serde::Serialize)]
pub struct Snapshot {
    pub cpu_usage: f32,
    pub cpu_per_core: Vec<f32>,
    pub mem_used_mb: u64,
    pub mem_total_mb: u64,
    pub swap_used_mb: u64,
    pub swap_total_mb: u64,
    pub uptime_secs: u64,
}

impl SystemMonitor {
    pub fn new() -> (Self, watch::Receiver<Snapshot>) {
        let (tx, rx) = watch::channel(Snapshot::default());
        (
            Self {
                sys: System::new_all(),
                tx,
            },
            rx,
        )
    }

    pub fn snapshot(&mut self) -> Result<Snapshot> {
        self.sys.refresh_cpu_all();
        self.sys.refresh_memory();
        Ok(self.collect())
    }

    pub async fn run(&mut self, interval_ms: u64) -> Result<()> {
        loop {
            self.sys.refresh_all();
            let snap = self.collect();
            debug!(
                "CPU: {:.1}%  MEM: {}/{}MB",
                snap.cpu_usage, snap.mem_used_mb, snap.mem_total_mb
            );
            let _ = self.tx.send(snap);
            tokio::time::sleep(tokio::time::Duration::from_millis(interval_ms)).await;
        }
    }

    fn collect(&self) -> Snapshot {
        let cpu_usage = self.sys.global_cpu_usage();
        let per_core: Vec<f32> = self.sys.cpus().iter().map(|c| c.cpu_usage()).collect();
        Snapshot {
            cpu_usage,
            cpu_per_core: per_core,
            mem_used_mb: self.sys.used_memory() / 1024 / 1024,
            mem_total_mb: self.sys.total_memory() / 1024 / 1024,
            swap_used_mb: self.sys.used_swap() / 1024 / 1024,
            swap_total_mb: self.sys.total_swap() / 1024 / 1024,
            uptime_secs: System::uptime(),
        }
    }
}
