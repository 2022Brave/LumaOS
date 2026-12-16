# Creative vault — native visual batch

Selected source references (ideas only; no external code or runtime imported):
- https://github.com/franciscop/ola : continuous retargeting/interpolation. Native rotation settle retargets from current progress.
- https://github.com/motiondivision/motion and https://motion.dev/docs/animate : gesture and animation patterns; native Compose spring release and Luma easing.
- https://github.com/pbakaus/impeccable : audit and polish for hierarchy, overflow, responsive behavior. Preserve OEM accent, replace text glyphs, adapt compact artwork layout.
- https://github.com/xintu1314/screenbench : visual workbench and optical/physics motion references; native bounded artwork shader only. No claim to use paid motion packs or copy their shaders.
- https://github.com/airbnb/lottie-android : candidate for future vetted authored animation assets, not a dependency in this batch.

The Amir Mushich lab URL could not be opened during review. No code was copied from it.
Actual seek remains Android media-session controlled; custom track is a decorative deformation, not audio visualization. RTL and touch semantics retained by Material Slider. Map buttons use native camera actions. Artwork optical effect requires API 33+ and existing size/hardware/motion checks. No full map/backdrop refraction.

Acceptance: check 48dp playback and seek affordances, portrait and short landscape clipping, drag release and rapid track changes, disabled controls, RTL, no media access, API 30 fallback and API 35 shader. Compare actual device screenshots with original nine references. Measure frame timing on head unit and phone before claiming FPS or flicker improvement.

## Follow-up cockpit batch
Impeccable's design review and polish workflow informs schematic visual selection, responsive sizing, and removal of overlapping panels. Huashu Motion is a launch-film resource, not a native Android UI runtime; the startup reveal here is independently authored native Canvas and Compose, with no imported video, audio, or dependencies. It is brief and retains the system motion-policy guard.
- https://github.com/pbakaus/impeccable
- https://github.com/alchaincyf/huashu-motion
Horizon uses non-overlapping compact landscape panes. Full-height Horizon remains an overlay layout on larger viewports. Family previews are schematic illustrations, not live screenshots. Real device review remains required.
