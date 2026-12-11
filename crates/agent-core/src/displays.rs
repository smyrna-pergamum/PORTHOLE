//! Which phone shows which PC screen. Up to [`MAX_EXTENDED`] phones extend
//! the desktop, each onto its own virtual monitor (the PC plus two phones:
//! three screens). Any other Win+P mode is set by one phone at a time; the
//! others show the same picture.

use crate::stream::Target;

/// Phones that can extend the desktop at once.
pub const MAX_EXTENDED: usize = 2;

#[derive(Debug, Clone, PartialEq, Eq)]
pub enum DisplayClaim {
    /// This phone sets the projection mode (duplicate, PC only, second only).
    Owner,
    /// This phone extends the desktop onto a screen of its own.
    Extend,
    /// Another phone decides the mode; this one shows the same picture.
    Viewer { owner: String, mode: String },
    /// [`MAX_EXTENDED`] phones already extend; this one shows the first one's screen.
    Full { first: String },
}

/// What letting go of a phone changed.
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub struct Release {
    /// It extended: the remaining extended screens need arranging again.
    pub extenders_changed: bool,
    /// No phone holds a screen any more: the PC's layout can go back.
    pub idle: bool,
}

struct Holder {
    id: u64,
    device: String,
    mode: String,
}

struct Extender {
    id: u64,
    device: String,
    target: Target,
}

#[derive(Default)]
pub struct Displays {
    owner: Option<Holder>,
    extenders: Vec<Extender>,
}

impl Displays {
    pub fn claim(&mut self, id: u64, device: &str, mode: &str, target: &Target) -> DisplayClaim {
        if mode == "extend" {
            self.claim_extend(id, device, target)
        } else {
            self.claim_mode(id, device, mode)
        }
    }

    fn claim_extend(&mut self, id: u64, device: &str, target: &Target) -> DisplayClaim {
        if let Some(o) = self.owner.as_ref().filter(|o| o.id != id) {
            return DisplayClaim::Viewer {
                owner: o.device.clone(),
                mode: o.mode.clone(),
            };
        }
        self.owner = None;
        if self.is_extender(id) {
            return DisplayClaim::Extend;
        }
        if self.extenders.len() >= MAX_EXTENDED {
            return DisplayClaim::Full {
                first: self.extenders[0].device.clone(),
            };
        }
        self.extenders.push(Extender {
            id,
            device: device.to_string(),
            target: target.clone(),
        });
        DisplayClaim::Extend
    }

    fn claim_mode(&mut self, id: u64, device: &str, mode: &str) -> DisplayClaim {
        self.extenders.retain(|e| e.id != id);
        if let Some(first) = self.extenders.first() {
            return DisplayClaim::Viewer {
                owner: first.device.clone(),
                mode: "extend".into(),
            };
        }
        match self.owner.as_ref() {
            Some(o) if o.id != id => DisplayClaim::Viewer {
                owner: o.device.clone(),
                mode: o.mode.clone(),
            },
            _ => {
                self.owner = Some(Holder {
                    id,
                    device: device.to_string(),
                    mode: mode.to_string(),
                });
                DisplayClaim::Owner
            }
        }
    }

    pub fn release(&mut self, id: u64) -> Release {
        let before = self.extenders.len();
        self.extenders.retain(|e| e.id != id);
        if self.owner.as_ref().is_some_and(|o| o.id == id) {
            self.owner = None;
        }
        Release {
            extenders_changed: self.extenders.len() != before,
            idle: self.idle(),
        }
    }

    pub fn is_extender(&self, id: u64) -> bool {
        self.extenders.iter().any(|e| e.id == id)
    }

    /// The extending phones' screen slots, in the order they joined.
    pub fn extender_targets(&self) -> Vec<Target> {
        self.extenders.iter().map(|e| e.target.clone()).collect()
    }

    pub fn idle(&self) -> bool {
        self.owner.is_none() && self.extenders.is_empty()
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use std::sync::{Arc, Mutex};

    fn slot() -> Target {
        Arc::new(Mutex::new(None))
    }

    #[test]
    fn two_phones_extend_and_a_third_mirrors() {
        let mut d = Displays::default();
        assert_eq!(d.claim(1, "A", "extend", &slot()), DisplayClaim::Extend);
        assert_eq!(d.claim(2, "B", "extend", &slot()), DisplayClaim::Extend);
        assert_eq!(
            d.claim(3, "C", "extend", &slot()),
            DisplayClaim::Full { first: "A".into() }
        );
        assert_eq!(d.extender_targets().len(), 2);
        // Asking again keeps the phone's own screen.
        assert_eq!(d.claim(2, "B", "extend", &slot()), DisplayClaim::Extend);
        assert_eq!(d.extender_targets().len(), 2);
    }

    #[test]
    fn other_modes_wait_for_the_extended_screens() {
        let mut d = Displays::default();
        d.claim(1, "A", "extend", &slot());
        assert_eq!(
            d.claim(2, "B", "duplicate", &slot()),
            DisplayClaim::Viewer {
                owner: "A".into(),
                mode: "extend".into()
            }
        );
        // The extending phone itself may switch to another mode.
        assert_eq!(d.claim(1, "A", "duplicate", &slot()), DisplayClaim::Owner);
        assert!(!d.is_extender(1));
    }

    #[test]
    fn first_phone_owns_the_other_modes() {
        let mut d = Displays::default();
        assert_eq!(d.claim(1, "A", "duplicate", &slot()), DisplayClaim::Owner);
        let viewer = DisplayClaim::Viewer {
            owner: "A".into(),
            mode: "duplicate".into(),
        };
        assert_eq!(d.claim(2, "B", "pc_only", &slot()), viewer);
        assert_eq!(d.claim(2, "B", "extend", &slot()), viewer);
        assert_eq!(d.claim(1, "A", "extend", &slot()), DisplayClaim::Extend);
    }

    #[test]
    fn releasing_reports_what_changed() {
        let mut d = Displays::default();
        d.claim(1, "A", "extend", &slot());
        d.claim(2, "B", "extend", &slot());
        assert_eq!(
            d.release(1),
            Release {
                extenders_changed: true,
                idle: false
            }
        );
        assert_eq!(d.claim(3, "C", "extend", &slot()), DisplayClaim::Extend);
        d.release(2);
        assert_eq!(
            d.release(3),
            Release {
                extenders_changed: true,
                idle: true
            }
        );
        assert!(d.idle());
    }
}
