# Multi-device roadmap (after Android is complete)

`core-engine` is plain Kotlin with no Android dependency: its policy, aggregation and domain rules
can be reused on the JVM (Windows/macOS desktop) or ported 1:1 to TypeScript/Swift. Platform layers
are written per OS — no Android API is assumed elsewhere.

| Phase | Platform | Website layer | Visual layer | Notes |
|---|---|---|---|---|
| 2 | Windows | Local DNS proxy service, or Windows Filtering Platform driver (signed) | Desktop screen capture (`Windows.Graphics.Capture`) with visible indicator + overlay | Needs admin install; consider Windows Family Safety interop |
| 3 | Chrome / Edge / Firefox | `declarativeNetRequest` domain rules | Content script: blur/block `<img>`/`<video>` in the page using ONNX Runtime Web / TF.js on-device | Manifest V3; reuse the existing 17π Chrome extension work |
| 4 | macOS | `NEDNSProxyProvider` / `NEFilterDataProvider` (Network Extension) | ScreenCaptureKit with user consent + overlay window | Needs Apple Developer Program + entitlements |
| 5 | iPhone / iPad | `NEFilterDataProvider` (supervised devices) or `NEDNSProxyProvider`; Screen Time `ManagedSettings` web content filter with Family Controls entitlement | iOS does **not** allow capturing other apps' screens; `SensitiveContentAnalysis` framework only for content the app itself displays | Apple's entitlement approval required |
