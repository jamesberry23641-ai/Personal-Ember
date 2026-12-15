# Contributing to Embodiment

## Module ownership
| Module | Owner |
|---|---|
| root build files, :app (Application, MainActivity, nav, service, settings, kill switch, private-mode gate), :core:permissions | Android Architect |
| :core:bridge (contracts are Architect-created; dispatcher, brain, localhost server, action log are Integrator-owned) | Android Architect / Capability Integrator |
| :body-ui (avatar, theming, main screen) | Body Designer |
| :capabilities (camera, mic, TTS/STT, location, sensors, storage...) | Capability Integrator |

Propose cross-module changes in docs/COORDINATION.md before editing another owner's module.

## Adding an action
1. In :capabilities, implement Capability (or the bridge's DescribedCapability to publish parameter schemas). The name is the prefix: capability "camera" handles "camera.capture".
2. Check the consent toggle and the Android permission inside the capability; use graph.sensors.acquire("camera") while a sensor is in use and register a stop hook with the KillSwitch.
3. Register it with graph.bridge.register(...) in EmberGraph.
4. Add a unit test. Never log media, audio or private-mode state.

## Rules for the public repo
This code is destined for a PUBLIC repository (github.com/jamesberry23641-ai/Personal-Ember, branch embodiment/app). Never commit: keystores, model weights (.task/.litertlm/.gguf/.bin), the private asset pack (private-pack/, *.emberpack, assets/private/), anything from /workspace/embodiment-private, logs, recordings, local.properties or secrets. The app has no INTERNET permission; keep it that way unless James decides otherwise.

### Pre-push guard
scripts/check-public.sh fails when any tracked or staged file (or any commit being pushed) matches those patterns, or when the checkout lives under /workspace/embodiment-private. Enable the hook once per clone:

    git config core.hooksPath .githooks

Run it by hand any time with scripts/check-public.sh. The hook runs it with --pre-push and also inspects every commit in the push range.
