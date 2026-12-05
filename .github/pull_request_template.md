## Summary

Describe the user-visible change and the technical approach.

## Verification

- [ ] Protocol tests pass (`:ts6-protocol:test`), if affected
- [ ] App & audio unit tests pass (`:audio-opus:testDebugUnitTest`, `:app:testDebugUnitTest`)
- [ ] Android lint passes (`:audio-opus:lintDebug`, `:app:lintDebug`)
- [ ] Debug APK builds (`:app:assembleDebug`)
- [ ] RTL layout (`fa`/`ar`) and translations were verified, if UI/strings changed
- [ ] Physical-device behavior was tested, if applicable

## Safety and licensing

- [ ] No credentials, server addresses, identities, participant data, APKs, or signing material are included
- [ ] New third-party material is identified in `THIRD_PARTY_NOTICES.md` and compatible with AGPL-3.0
- [ ] Documentation (`README.md`, `docs/`, `CHANGELOG.md`) and tests were updated where needed

## Known limitations

List remaining limitations or write `None`.
