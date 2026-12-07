## Summary
<!-- Describe what this PR changes and why -->

## Verification
- [ ] `./gradlew :app:testDebugUnitTest --tests com.example.MpesaParserAndUssdTest` passes
- [ ] `./gradlew :app:assembleDebug` succeeds
- [ ] Tested in Dry-Run Safe Mode (and/or physical SIM if USSD-related)

## Open-Source Safety Checklist
- [ ] No API keys, `.env` files, `google-services.json`, or production keystores (`*.jks`) included
- [ ] No real customer phone numbers, names, or live M-Pesa codes in tests or screenshots
- [ ] No changes that bypass `mpesaCode` deduplication or serialized USSD execution
