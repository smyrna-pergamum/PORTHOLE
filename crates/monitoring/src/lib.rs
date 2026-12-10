use anyhow::Result;
use sysinfo::{Disks, Networks, System};
use tokio::sync::broadcast;
use tracing::debug;

pub struct SystemMonitor {
    sys: System,
    disks: Disks,
    networks: Networks,
    tx: broadcast::Sender<Snapshot>,
}

#[derive(Debug, Clone, Default, serde::Serialize)]
pub struct ProcessInfo {
    pub pid: u32,
    pub name: String,
    pub cpu: f32,
    pub mem_mb: u64,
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
    // Disk
    pub disk_read_kb: u64,
    pub disk_write_kb: u64,
    pub disk_used_gb: f64,
    pub disk_total_gb: f64,
    // Network
    pub net_rx_kb: u64,
    pub net_tx_kb: u64,
    // Top processes
    pub processes: Vec<ProcessInfo>,
}

impl SystemMonitor {
    pub fn new() -> (Self, broadcast::Receiver<Snapshot>) {
        let (tx, rx) = broadcast::channel(8);
        (
            Self {
                sys: System::new_all(),
                disks: Disks::new_with_refreshed_list(),
                networks: Networks::new_with_refreshed_list(),
                tx,
            },
            rx,
        )
    }

    pub fn subscribe(&self) -> broadcast::Receiver<Snapshot> {
        self.tx.subscribe()
    }

    pub fn snapshot(&mut self) -> Result<Snapshot> {
        self.sys.refresh_cpu_all();
        self.sys.refresh_memory();
        self.sys
            .refresh_processes(sysinfo::ProcessesToUpdate::All, true);
        self.disks.refresh(false);
        self.networks.refresh(false);
        Ok(self.collect())
    }

    pub async fn run(&mut self, interval_ms: u64) -> Result<()> {
        loop {
            self.sys.refresh_all();
            self.disks.refresh(false);
            self.networks.refresh(false);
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

        // Disk aggregates
        let (mut disk_read_kb, mut disk_write_kb) = (0u64, 0u64);
        let (mut disk_used_bytes, mut disk_total_bytes) = (0u64, 0u64);
        for disk in self.disks.iter() {
            disk_used_bytes += disk.total_space().saturating_sub(disk.available_space());
            disk_total_bytes += disk.total_space();
        }
        // Per-process disk I/O (read/write bytes since last refresh)
        for proc in self.sys.processes().values() {
            let du = proc.disk_usage();
            disk_read_kb += du.read_bytes / 1024;
            disk_write_kb += du.written_bytes / 1024;
        }

        // Network
        let (mut rx_kb, mut tx_kb) = (0u64, 0u64);
        for net in self.networks.values() {
            rx_kb += net.received() / 1024;
            tx_kb += net.transmitted() / 1024;
        }

        // Top 8 processes by CPU
        let mut procs: Vec<ProcessInfo> = self
            .sys
            .processes()
            .iter()
            .map(|(pid, p)| ProcessInfo {
                pid: pid.as_u32(),
                name: p.name().to_string_lossy().into_owned(),
                cpu: p.cpu_usage(),
                mem_mb: p.memory() / 1024 / 1024,
            })
            .collect();
        procs.sort_by(|a, b| {
            b.cpu
                .partial_cmp(&a.cpu)
                .unwrap_or(std::cmp::Ordering::Equal)
        });
        procs.truncate(8);

        Snapshot {
            cpu_usage,
            cpu_per_core: per_core,
            mem_used_mb: self.sys.used_memory() / 1024 / 1024,
            mem_total_mb: self.sys.total_memory() / 1024 / 1024,
            swap_used_mb: self.sys.used_swap() / 1024 / 1024,
            swap_total_mb: self.sys.total_swap() / 1024 / 1024,
            uptime_secs: System::uptime(),
            disk_read_kb,
            disk_write_kb,
            disk_used_gb: disk_used_bytes as f64 / 1_073_741_824.0,
            disk_total_gb: disk_total_bytes as f64 / 1_073_741_824.0,
            net_rx_kb: rx_kb,
            net_tx_kb: tx_kb,
            processes: procs,
        }
    }
}
