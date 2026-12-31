# Native motion and resource audit (4.4.17)

Baseline: passing build #363, 4.4.16. All references are research inputs, not bundled JS dependencies or copied source.

- [Bézier Easing](https://github.com/gre/bezier-easing): native Compose easing, 0.22/1/0.36/1 continuity; 0.2/0/0/1 for press. 90ms press, 180ms release.
- [Motion](https://github.com/motiondivision/motion): existing theme springs and continuity; fixed hit regions; use bounded no-overshoot feedback for toggles/buttons.
- [Animate UI](https://github.com/imskyleen/animate-ui): native animated switch thumb; native checked semantics and action stay immediate. Commons Clause license; no code imported.
- [NumberFlow](https://github.com/barvian/number-flow): tabular figure request on current speed, journey metrics and recorded fuel; no rolling or interpolating live speed, range, ETA or critical data. Font support to be visually verified.
- [Magic UI](https://github.com/magicuidesign/magicui): recorded fuel chart progress transition, no invented data or loading states.
- [dnd kit](https://github.com/clauderic/dnd-kit): direct drag updates use current draft state rather than waiting for recomposition; existing collision constraints, grid snap and nudge remain.
- [Liquid Glass React](https://github.com/rdev/liquid-glass-react): retain existing bounded AGSL optics; web displacement is not a native framebuffer sampler. Actual map backdrop optics still require validation.
- [React Bits](https://github.com/DavidHDev/react-bits): selective reference only; no continuous backgrounds or split-text while driving; Commons Clause license.
- [affectUI](https://github.com/flohoeller/affectui): reference for component and diagnostic composition, no React runtime.
- [UI UX Pro Max](https://github.com/nextlevelbuilder/ui-ux-pro-max-skill): design-system audit criteria: stable layout, legibility at a glance, native input semantics, reduce motion, adaptive widths and no exclusive gesture requirements.
- [Public APIs](https://github.com/public-apis/public-apis): Open-Meteo forecast/AQI already exists. Consider OpenAQ, fuel-price estimates, vehicle spec lookup only after India coverage, attribution, privacy, terms, rate limits and accuracy checks. No new provider enabled; Google remains intended navigation provider.

## Acceptance
- Verify Lite, active-driving, Retro, Eco, thermal and reduced-motion paths snap instead of adding decorative motion.
- On eligible parked devices switch thumb remains within track, actual checked semantics update immediately; validate RTL and disabled state.
- Verify live telemetry updates directly and remains readable across digit-count changes.
- Verify drag events accumulate correctly, with existing bounds/collision constraints and 8dp snapping.
- Compare actual 60/120/144Hz frame timing and thermals on physical units; CI does not measure hardware refresh.
- Release integration with separate main encrypted CarLink changes remains pending.
