mod ffi;
mod gl_bridge;
mod player;

pub use player::{HwAccelProfile, MpvGpuPlayer, MpvTelemetry, MpvVisualParams};

#[cfg(test)]
mod tests {
    use super::*;
    use crate::ffi::MpvVtable;

    #[test]
    fn windows_hwdec_priority_chains_are_valid() {
        let d3d = HwAccelProfile::Direct3D11Priority.mpv_hwdec_string();
        let vk = HwAccelProfile::VulkanPriority.mpv_hwdec_string();
        let cpu = HwAccelProfile::SoftwareCpu.mpv_hwdec_string();

        assert_eq!(cpu, "no");
        assert!(!d3d.is_empty());
        assert!(!vk.is_empty());

        #[cfg(windows)]
        {
            assert!(d3d.starts_with("d3d11va,vulkan,d3d11va-copy"));
            assert!(vk.starts_with("vulkan,d3d11va,vulkan-copy"));
        }
    }

    #[test]
    fn telemetry_badge_formats_hwdec_and_cpu_cleanly() {
        let mut t = MpvTelemetry::default();
        assert_eq!(t.short_badge(), "GPU Ready");

        t.active_hwdec = "d3d11va".to_string();
        t.estimated_fps = 59.94;
        t.dropped_frames = 0;
        assert_eq!(t.short_badge(), "D3D11VA • 59.9 fps • 0 drops");
    }

    #[test]
    fn dll_candidate_search_paths_are_populated() {
        let paths = MpvVtable::candidate_paths();
        assert!(!paths.is_empty());
    }
}
