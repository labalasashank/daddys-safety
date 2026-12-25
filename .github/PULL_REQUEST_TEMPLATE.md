## Summary


## Related Issue / Milestone


## Type of Change
- [ ] Bug fix
- [ ] New feature
- [ ] Security / RLS hardening
- [ ] Documentation / repository polish
- [ ] Refactor / chore

## Verification Checklist
- [ ] `./gradlew :core:model:test :core:data:testDebugUnitTest :app-parent:testDebugUnitTest :app-kids:testDebugUnitTest` passes
- [ ] `./gradlew :app-parent:assembleDebug :app-kids:assembleDebug` succeeds
- [ ] `node --test supabase/tests/security.test.mjs` passes (if backend touched)
- [ ] No secrets, `google-services.json`, `local.properties`, or keystores committed
- [ ] Tested on physical device (specify device & Android version) — *or explicitly noted as not yet tested on device*

## Privacy & Safety Check
- [ ] Preserves child-visible transparency and consent flows
- [ ] No covert surveillance or Android restriction bypasses introduced
