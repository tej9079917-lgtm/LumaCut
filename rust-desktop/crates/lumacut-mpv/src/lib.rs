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
        let copy = HwAccelProfile::Direct3D11Priority.mpv_hwdec_string();
        let vk = HwAccelProfile::VulkanPriority.mpv_hwdec_string();
        let zc = HwAccelProfile::ZeroCopyD3d11.mpv_hwdec_string();
        let cpu = HwAccelProfile::SoftwareCpu.mpv_hwdec_string();

        assert_eq!(cpu, "no");
        assert!(!copy.is_empty());
        assert!(!vk.is_empty());
        assert!(!zc.is_empty());

        #[cfg(windows)]
        {
            assert!(copy.starts_with("d3d11va-copy,dxva2-copy,vulkan-copy"));
            assert!(vk.starts_with("vulkan-copy,d3d11va-copy"));
            assert!(zc.starts_with("d3d11va,vulkan,d3d11va-copy"));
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

        t.active_hwdec = "d3d11va-copy".to_string();
        t.render_ms = 3.2;
        t.preview_scale = 0.75;
        t.fx_light_mode = true;
        t.using_proxy = true;
        let timing = t.timing_badge();
        assert!(timing.contains("D3D11VA-COPY"));
        assert!(timing.contains("3.2ms"));
        assert!(timing.contains("75%"));
        assert!(timing.contains("LiteFX"));
        assert!(timing.contains("PXY"));
    }

    #[test]
    fn dll_candidate_search_paths_are_populated() {
        let paths = MpvVtable::candidate_paths();
        assert!(!paths.is_empty());
    }
}
