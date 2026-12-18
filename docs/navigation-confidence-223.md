# LumaOS 2.2.3 navigation confidence

- Chronological GPS provider handoff. An older cached fix cannot replay after a newer displayed measurement; the initial cache is evaluated as one batch.
- Navigation holds uncertain cross-track projections without advancing route, ETA or speech. Sustained clear departure and moving reversal feed the existing confirmed reroute gate.
- Stationary drift near a manoeuvre cannot advance the confirmed route inside the bounded GPS uncertainty envelope.
- Heading-up camera and look-ahead require the same location accuracy as the course arrow. Ambiguous progress cannot announce a manoeuvre.

These are confidence policies around existing route geometry and real measured GPS. They do not identify the vehicle's elevation or prove which parallel road or flyover it is on. Road tests on the head unit and phones remain necessary. Tests exercise synthetic route fixtures, provider ordering, departure, reversal, stationary progress, camera and speech.
