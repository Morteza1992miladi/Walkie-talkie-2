# WaveLink Field Intercom (Android)

Native Android Kotlin & Jetpack Compose rewrite of **WaveLink Field Intercom** (`موج‌بان`), built with Material Design 3, CameraX, DataStore, OkHttp, and Android foreground audio/mesh services.

## Core Features
- **Dual Transport Modes**:
  - **Internet Mode**: AES-256-GCM encrypted real-time voice, live video frames, chat, and chunked media over WSS MQTT (`broker.emqx.io`, `broker.hivemq.com`, `test.mosquitto.org`) and optional custom WaveLink WebSocket/HTTP server.
  - **Wi-Fi / Hotspot Direct Mode (Zero Internet)**: Native UDP (`45678`) and TCP (`45679`) LAN discovery and encrypted mesh relay via `KeepAliveService`, plus offline `WL1:`/`WL0:` QR code pairing and 1-tap Wi-Fi settings access.
- **Push-to-Talk & 2-Way Open Mic**: Low-latency `AudioRecord`/`AudioTrack` PCM transceiver with hardware noise suppression, echo cancellation, automatic gain control, roger beep, speaker boost (`30%–300%`), and a live 16-bar audio spectrum visualizer.
- **CameraX Field Camera & Live Video Call**: Live HD video call streaming, photo capture & video recording with Wide/Standard/Macro lens modes, tap-to-focus, 4-mode flash, gallery Photo Picker, and SAF file attachments saved to Downloads.
- **Live Radar, Ring Invites & Call History**: Animated radar dish, 1-tap call ring notifications, trusted passwordless contacts, and persisted session history.
- **Night Torch Signaling Deck**: Adjustable beam brightness (API 33+ strength control) and 6 optical patterns (Steady, Slow Blink, Fast Strobe, 2x/3x Pause, SOS Morse), plus Pocket/Tower Screen Lock and 28 languages with instant RTL/LTR switching.
