# 2.0.5 journey feedback refinement
- Hide secondary map buttons in immersive mode using shared composition state and short fades; attribution, GPS state, route and marker stay visible.
- Heading-up default; measured-heading camera look-ahead bounded at 150 m, active only at street zoom and reliable movement. Actual fix and route calculations untouched. Smooth display heading only; do not extrapolate location.
- Dark online style overrides recognized road line colors without changing geometry or labels. Provider layer naming and real-world legibility must be checked on a device.
- Allocate less cockpit space to journey metrics; adapt layout and typography to tile dimensions. Improve gauge ticks and cached projected vehicle sprite. This is not a live 3D renderer.
- Preserve verified OTA state across Settings page navigation; primary install action is visible after verification, blocked while moving or navigating. Actual install re-verifies and requires explicit stationary confirmation.
- Test portrait/landscape, immersive interactions, active routes and stale GPS, OTA blocked/unblocked flow, head unit performance and road contrast. No physical FPS or navigation accuracy claims.
