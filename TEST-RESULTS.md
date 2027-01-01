# Cloud smoke test — 1 January 2027

- 35 Vietnamese command parser cases passed: app open, YouTube title search and direct links/handles, VTV1–4 intent, remote keys, unsupported and malicious commands rejected.
- 8 command executor checks passed, including explicit VTVgo component, escaped search terms, only allowlisted apps/keys, and refusing to select VTV channel if focus is wrong.
- Simulated ADB handshake, output and close passed.
- 8 HTTP gateway pairing/token/CORS checks passed; rejected unknown origin, wrong token, invalid JSON.
- Local TLS fixture with generated root/leaf and IP SAN passed, including UTF-8 authenticated response. The fixture certificate and keys are not included.
- 8 browser mock checks passed: secure context, QR parameters, speech recognition callback with Vietnamese transcript, automatic send, re-pair and fallback. No real microphone used.
- Android receiver APK compiled (API 26+, target 32 for this private Android 12 prototype), signed with cloud-only test key, APK signature v2/v3 verified; about 285 KiB. APK is a build test, not a published or installed release.

Physical verification is pending: actual TXP TV loopback ADB transport; local TLS certificate trust on iPhone/Android; QR and real voice; VTV channel focus and playback; YouTube search/open on the receiver; service survival after Mac off and Box reboot. No claim of full operation until these checks pass. Mac was offline; GitHub Pages original UI already live, revised code not pushed from cloud because GitHub authentication lives on Mac.
