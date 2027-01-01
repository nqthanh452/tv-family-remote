# Cloud smoke test — 1 January 2027

- 35 Vietnamese command parser cases passed: app open, YouTube title search and direct links/handles, VTV1–4 intent, remote keys, unsupported and malicious commands rejected.
- 8 command executor checks passed, including explicit VTVgo component, escaped search terms, only allowlisted apps/keys, and refusing to select VTV channel if focus is wrong.
- Simulated ADB handshake, output and close passed.
- 8 HTTP gateway pairing/token/CORS checks passed; rejected unknown origin, wrong token, invalid JSON.
- Local TLS fixture with generated root/leaf and IP SAN passed, including UTF-8 authenticated response. The fixture certificate and keys are not included.
- 8 browser mock checks passed: secure context, QR parameters, speech recognition callback with Vietnamese transcript, automatic send, re-pair and fallback. No real microphone used.
- Android receiver APK compiled (API 26+, target 32 for this private Android 12 prototype), signed with cloud-only test key, APK signature v2/v3 verified; about 285 KiB. APK is a build test, not a published or installed release.

Physical verification is pending: actual TXP TV loopback ADB transport; local TLS certificate trust on iPhone/Android; QR and real voice; VTV channel focus and playback; YouTube search/open on the receiver; service survival after Mac off and Box reboot. No claim of full operation until these checks pass. Mac was offline; GitHub Pages original UI already live, revised code not pushed from cloud because GitHub authentication lives on Mac.

## Physical TXP Ultra — 2027-01-01
- Installed separately using owner's local test signing key. V3 Home unchanged.
- Receiver service foreground; HTTPS verified using the constrained local CA, exact origin, status OK. Invalid token returns HTTP 403.
- Physical response verified for Vietnamese commands opening VTVgo, YouTube, Netflix, CH Play, Settings, DL Tivi and Home. YouTube name searches sent; no automatic video playback claimed.
- VTV1, 2, 3, 4: confirmed focused channel with visual fingerprint on version 316 (1280x720), opened VTVgo player for each. Continuous video playback not verified; source app may still load ads or stream.
- Navigation and volume key commands accepted; volume state and V3 Home restored.
- GitHub Pages deployment verified; real iPhone/Android microphone, browser local-network permission/cert trust and physical reboot remain pending owner-side testing.

## Same-origin HTTPS fallback
The phone reached the receiver's public-trust HTTPS hostname, but the cross-origin request from Pages remained blocked on the phone. The receiver can now serve the same static UI directly at its configured HTTPS hostname, avoiding cross-origin/private-network fetch restrictions. Assets are included from docs at build time; no token is embedded. Verified static response matches docs/index.html, and same-origin authenticated status and Home return HTTP 200 on the actual receiver. Gateway tests cover static routing, wrong host, wrong token and origin rejection.

## Native touchpad and keyboard
- Android's local HID tool registered a CURSOR | EXTERNAL device, verified actual mouse icon on television and click opened YouTube from V3. Pointer movement and scroll commands accepted in roughly 60–100 ms after initialization; first HID registration ~900 ms in the observed LAN test. Bounded excessive movement returned HTTP 400.
- Keyboard ASCII input visibly appended "science" in YouTube's focused search field. YouTube does not accept clipboard paste of Vietnamese accents on this device, so Vietnamese keyboard input is transliterated for that app; actual screen displayed "tieng viet". Dedicated text search uses original accents. Other application's native paste support varies and is unverified.
- Unit tests: parser, command executor, ADB, 19 gateway checks, 11 existing web mocks, 6 new touchpad/keyboard browser gesture mocks. Real iPhone gesture testing remains to be performed by owner.
