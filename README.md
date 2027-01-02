# TV Gia đình Remote

A Vietnamese, family-friendly remote for the owner's Android TV box. The public HTTPS frontend is hosted on GitHub Pages; the separately installed, authenticated HTTPS receiver runs on the TV itself. No Mac is needed at runtime after setup, if the TV receiver and phone pairing are successfully verified.

**Status:** receiver installed on a physical TXP Ultra. Verified authenticated local HTTPS, Home, VTVgo launch, and YouTube search; actual iPhone/Android voice and continuous live playback remain pending device tests. This is a private sideload pilot, not a Play Store-ready universal remote.

## What the pilot supports

- Vietnamese intent parsing: open YouTube, VTVgo, Netflix, CH Play, settings, home and basic remote keys; search YouTube by a natural-language title or topic (accented or unaccented); open an explicit YouTube video link or channel handle/URL; volume and navigation.
- Built-in Web Speech recognition where supported, with keyboard dictation/type fallback. Safari requires available Siri speech recognition and permission. No paid LLM service is required for the allowlisted command set. Voice recognition may use device/platform speech services depending on the browser and language.
- VTV1–4: experimental VTVgo navigation, selects a channel only if its focused accessibility label or the verified visual channel fingerprint on the observed VTVgo version and layout is confirmed. If the app UI does not expose the target or the app is not ready, the receiver reports that and stops. It never reports video playback merely from sending a key.
- Once-paired phone: opens the HTTPS frontend, which sends commands directly to the local receiver by HTTPS. The phone stores only device endpoint and random receiver token. No outbound server callback, analytics or Internet-exposed command endpoint.
- Exact-origin CORS and random token authentication; bounded requests and an allowlist of commands. No arbitrary ADB shell ingress, no root, no firmware changes.

## Deployment (owner/caregiver, one-time)

1. Verify the receiver target is the owner's TXP Ultra, V3 Home remains selected, and the TV is idle. **Do not modify its current launcher, installed apps, bootloader or firmware.** This test receiver uses the owner's **existing** loopback ADB service at `127.0.0.1:5555`; it fails safely if unavailable or authorization is required, does not enable it or bypass authentication. The TV's pre-existing unauthenticated network ADB is itself a security concern; do not use this pilot on public Wi-Fi or expose TCP 5555/8443 with router port forwarding. A production store app needs a supported, authenticated TV-control protocol instead of relying on this debug configuration.
2. Build the test APK with `receiver/build-local.sh`, using Android SDK API 34 + build tools, JDK 17, ZXing Core 3.5.3 and a private local debug test keystore (see env vars in the script). Install via ADB on the authorized device. The APK contains **no TLS private key or pairing secret**. It is a debuggable pilot so the owner can inject the device's TLS container into private app files using `run-as`. Do not ship this APK to the Play Store.
3. Resolve the TV's current local IP. Reserve that IP on the home router if available, so the TLS IP SAN remains valid. On the owner's Mac run `receiver/provision-certificate.sh PRIVATE_TV_IPV4 NEW_PRIVATE_OUTPUT_DIRECTORY`. It creates a one-device locally signed certificate restricted to the specified address, a public CA certificate/profile and a private PKCS12 container. The CA signing private key is ephemeral. Never push `receiver.p12`, any certificate, key, phone pairing link, or actual TV IP into the repository. Use the private output directory only.
4. With the owner authorized, provision the receiver container to its private app storage using the exact target-specific ADB executable, environment/serial selected above. Example using `adb` with the intended device already selected (do not type an unverified address): `adb shell -T 'run-as vn.familytv.remote sh -c "mkdir -p files && umask 077 && cat > files/receiver.p12 && chmod 600 files/receiver.p12"' < PRIVATE_OUTPUT_DIRECTORY/receiver.p12`. Check `adb shell run-as vn.familytv.remote ls -l files/receiver.p12`. If `run-as` is unsupported, stop rather than escalating to root.
5. Open `vn.familytv.remote/.PairActivity`. It starts the local receiver foreground service and displays a pairing QR. The service has a visible notification and starts at boot after the owner configured/enabled it. The app provides a stop button. Verify `https://TV_IP:8443` with `curl --cacert` from the same LAN using the exact origin and token, not `curl -k` for the final health check. Do not publish the QR or token publicly. Confirm certificate SAN, correct UI and receiver running.
6. The owner must choose whether to trust the device-specific local CA on each phone, or supply an owned domain and valid DNS-validated certificate for the receiver (no phone CA trust required). A private LAN IP cannot use the public GitHub Pages certificate. Explain the security implications and how to remove the profile; don't install a CA automatically or instruct the owner to bypass warnings. For iPhone, install the public `.mobileconfig`/`.cer` then manually enable full trust under Settings → General → About → Certificate Trust Settings per Apple documentation. On Android, install the public CA certificate through its security settings and confirm browser trust. **Never** deliver the private PKCS12 to phones. Only use the public cert/profile. The local CA is limited to the designated device IP by its name constraint, but trust behavior varies. Remove the profile when no longer using the pilot.
7. Scan the private QR in the TV receiver screen, confirm the browser's local-network permission if prompted, then permit speech/microphone for the HTTPS site. Add the validated site to the phone home screen. Test real iPhone and Android browsers; the cloud tests do not establish mobile browser permission support or execution on the TXP box. Mac can close only after the receiver's standalone health check and phone-to-TV commands pass.

## Acceptance checklist

| Test | Expected | Current evidence |
|---|---|---|
| Pairing and wrong token | Only valid token + exact origin can call API | HTTP/TLS fixture passes; physical pending |
| Vietnamese voice | Tap microphone; speak natural request; see transcript and send command | Mock SpeechRecognition callback and parser pass; real phone pending |
| Open VTVgo, YouTube, Netflix, CH Play, Settings | Correct app opens; Home returns V3 | VTVgo and YouTube previously verified on TXP through Mac prototype; receiver pending |
| VTV1 / VTV3 | Target channel focus verified and player opens | VTV1 focus/player tested manually; actual channel playback and other channels pending |
| Mở YouTube tìm bài hát Người Em Xa Quê | Search results open, do not automatically play | Previously verified TV search text; cloud parser/executor pass; full voice pathway pending |
| Mở chương trình thời sự 19 giờ trên YouTube | Appropriate search view, allow user to choose result | Parser tested; physical pending |
| Open explicit YouTube channel handle or video link | Safe accepted URI, no arbitrary URL injection | Parser and intent mapping; app handling pending |
| Increase/decrease volume, home/back | TV reacts without the Mac | Cloud transport mock only; physical pending |
| Mac off | Phone-to-Box HTTPS commands remain functional | Pending physical test |
| Reboot recovery | Local receiver restarts, V3 Home unchanged | Boot receiver implemented; do not reboot without confirming time is suitable; test pending |

## Tests

- `receiver/tests/run.sh`: parser + command allowlist/injection + mock ADB protocol.
- `JSON_JAR=/path/to/org.json.jar receiver/tests/run_gateway.sh`: exact origin, token, input size/shape and CORS/PNA.
- `receiver/tests/TlsTest.java`: locally generated fixture CA/leaf with IP SAN, TLS client verification, UTF-8 and authenticated command.
- `node tests/web-smoke.cjs`: mock browser pairing + speech transcript + command and keyboard fallback.
- Cloud build: APK compiled and signed with separate cloud test key; installer for physical TV should be signed with owner's local test key. Do not upload private keys or certs.

## Stop / rollback

Open TV Gia đình Remote and press “Tạm dừng điều khiển từ điện thoại” (disables its boot autostart and stops the service). Existing V3, V1/V2 and stock launcher are separate, unchanged. If the owner asks, uninstall only the receiver package `vn.familytv.remote`; never uninstall the original launcher/V3. On each paired phone remove local CA profile/cert and clear pairing data if stopping. Remove temporary Mac test server; it was configured to auto-expire. No router port forwarding.

## LG webOS second TV (optional)
The same local Android receiver can route the selected LG commands over a paired
webOS TLS WebSocket connection. The LG television does not need a new launcher or firmware.
Build additionally requires Java-WebSocket 1.5.7 and slf4j-api 2.0.6 (WEBSOCKET_JAR,
SLF4J_JAR), obtained from Maven Central. Provision a private lg-private.json config
in the receiver's app-private files, containing the verified LG LAN host, pinned
SHA-256 device certificate fingerprint, and owner-approved registration payload
with client key. Never commit this configuration, keys, device IPs or raw pairing
responses. Do not expose the receiver or ADB outside the home LAN.
The selector switches between the Android Box and LG; app opening, D-pad, volume,
pointer and focused-field input use the native TV remote interface. On the tested
LG, the installed YouTube app declares a contentTarget search parameter;
the receiver sends that intent, but the on-screen search result must be verified.
VTV channel selection inside the LG app is not yet automated. A stable local
network address is required for both devices; router DHCP reservations are preferred.
