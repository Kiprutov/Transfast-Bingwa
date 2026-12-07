# Contributing to Bingwa Sokoni

Thank you for helping improve **Bingwa Sokoni** for the open-source community!

## How to Contribute

1. **Fork** the repository and create a feature branch (`git checkout -b feat/better-ussd-parser`).
2. **Keep changes modular** and follow Kotlin official code style + Jetpack Compose Material 3 conventions.
3. **Add unit tests** for any new M-Pesa SMS regex patterns or USSD carrier response classifications in `app/src/test/java/com/example/MpesaParserAndUssdTest.kt`.
4. **Verify locally** before pushing:
   ```bash
   ./gradlew :app:compileDebugKotlin :app:testDebugUnitTest --tests com.example.MpesaParserAndUssdTest
   ```
5. **Open a Pull Request** describing what problem your change solves and how you tested it.

## Strict Safety & Privacy Rules for Contributors

- **NEVER commit real customer data:** Always anonymize M-Pesa SMS samples (use dummy names like `JOHN KAMAU`, dummy codes like `UB73K9P2L1`, and dummy numbers like `254712345678`).
- **NEVER commit secrets or signing keys:** Never commit `.env`, `google-services.json`, `*.jks`, `*.keystore`, `local.properties`, or hardcoded API keys.
- **Respect carrier safety:** Do not alter default behavior to skip deduplication (`mpesaCode` unique index) or allow parallel USSD execution.
