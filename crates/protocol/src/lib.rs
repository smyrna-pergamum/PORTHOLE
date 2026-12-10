pub mod generated {
    include!(concat!(env!("OUT_DIR"), "/porthole.v1.rs"));
}

pub use generated::*;
