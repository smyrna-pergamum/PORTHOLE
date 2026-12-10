// Plugin system — stub
pub trait Plugin: Send + Sync {
    fn name(&self) -> &str;
}
