# Threshold calibration

1. Use only legally obtained, appropriately licensed evaluation data, handled on an encrypted
   machine with restricted access. Do not commit any of it to Git. Never include anything
   involving minors.
2. Build three labelled groups: normal (including medical, educational, art, sport, swimwear,
   breastfeeding, documentary), suggestive, explicit.
3. Run the model offline over the set and record `ContentScores` per image.
4. Sweep `blockExplicit`, `blurExplicit`, `blurSuggestive`; report for each setting:
   - explicit → BLOCK recall, explicit shown-unprotected rate (must be near 0)
   - normal → BLUR/BLOCK false-positive rate (target < 2% for Standard)
5. Choose Standard and Strict presets from the curve; update `Sensitivity` in
   `SettingsRepository.kt` and the unit tests in `ThresholdPolicyTest`.
6. Repeat for videos with `TemporalAggregator` using per-frame scores.

Record the dataset source/licence, model version, chosen thresholds and metrics in
`docs/testing/TEST_REPORT.md`.
