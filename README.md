# Rokid Game Controller Apps

**로키드 글래스(Rokid Glasses / YodaOS-Sprite)** 에서 블루투스 게임 컨트롤러(**XInput 모드**)로 **네이티브 사진 촬영·동영상 녹화·A/B 길게 누르기 단축키**를 간편하게 사용할 수 있도록 만든 초경량 안드로이드 앱 3종입니다.

> **다운로드**: 컴파일된 APK 바이너리는 [GitHub Releases](https://github.com/pnpcrow/rokid-game-controller/releases)에서 바로 받을 수 있습니다.

---

## 추천 컨트롤러 & 호환성

<p align="center">
  <a href="https://iine.store/products/iine-gamebrick-mini-retro-controller">
    <img src="https://iine.store/cdn/shop/files/0_e6e20c65-51c7-44da-987f-c76abf842a6d.jpg?v=1757471069" alt="IINE GameBrick Mini Retro Controller" width="380" />
  </a>
</p>

### 추천 기준 기기: IINE GameBrick Mini (`L1161` / `L1162`)
- 본 프로젝트는 **IINE 컨트롤러 중 XInput 모드 키 커스텀을 지원하는 제품**, 특히 초소형 폼팩터의 **[IINE GameBrick Mini](https://iine.store/products/iine-gamebrick-mini-retro-controller)** 를 기준으로 가장 쾌적하게 사용할 수 있도록 설계되었습니다.
- GameBrick Mini의 **게임 컨트롤러(`C`, XInput) 모드**는 별도 설정 없이도 로키드 글래스 전 화면에서 **방향키 · 확인(`A`) · 뒤로가기(`B`)** 가 자연스럽게 동작하며, IINE 공식 앱을 통해 **한 손 파지 방향에 맞게 방향키 방향만 커스텀**하여 사용할 수 있습니다.
- 다만 XInput 모드에서는 로키드 글래스의 **카메라 사진 촬영 / 동영상 녹화**를 직접 호출할 수 없기 때문에, 이 3종 앱으로 해당 기능을 깔끔하게 보완합니다.
- 참고: [IINE GameBrick Mini 공식 제품 페이지](https://iine.store/products/iine-gamebrick-mini-retro-controller) · [공식 매뉴얼](https://iine.store/pages/gamebrick-mini-retro-controller-guide-manual)

### 범용 호환성 (다른 컨트롤러 지원)
- **XInput(표준 블루투스 게임패드) 모드를 지원하는 모든 컨트롤러**에서도 동일하게 사용할 수 있습니다.
  - 예: XInput 커스텀 지원 IINE 컨트롤러 전 제품, 8BitDo Micro / Zero 2, Xbox 무선 컨트롤러, 기타 표준 블루투스 미니 게임패드 등
  - `X` / `Y` 버튼이 있는 컨트롤러라면 `RokidABShortcut.apk` 설정에서 `X`(사진) / `Y`(동영상) 단독 버튼 매핑도 함께 사용할 수 있습니다.

---

## 포함된 로키드 글래스용 앱 3종

| APK 파일 | 패키지명 | 런처 이름 | 기능 | 권한 필요 |
|---|---|---|---|---|
| `RokidPhoto.apk` | `com.custom.rokidphoto` | **사진 촬영** | 로키드 홈 런처 앱 목록에서 선택 시 즉시 네이티브 사진 촬영 후 자동 종료 | **불필요** |
| `RokidVideo.apk` | `com.custom.rokidvideo` | **동영상 촬영** | 선택 시 네이티브 동영상 녹화 시작 / 녹화 중 다시 선택 시 정지 후 자동 종료 | **불필요** |
| `RokidABShortcut.apk` *(선택)* | `com.custom.rokidshortcut` | **촬영 단축키** | 어느 화면에서든 게임패드 **A 길게 누르기(0.55초) = 사진 촬영**, **B 길게 누르기(0.55초) = 동영상 시작/정지** *(짧게 누르기: A=선택, B=뒤로가기 유지 / X·Y 버튼 개별 ON·OFF 지원)* | 접근성 서비스 *(선택 설치)* |

### 주요 특징
- **로키드 네이티브 촬영 연동**: 촬영된 사진·동영상은 순정 셔터 버튼으로 찍은 것과 동일하게 **로키드 녹화 타이머/인디케이터 표시** 및 **Hi Rokid 앨범**에 그대로 저장됩니다.
- **펌웨어 자동 대응**:
  - **Rokid 펌웨어 1.28 이상**: `com.rokid.os.sprite.assistserver`의 `MasterAssistService` (`IAssistServer` Binder)에 직접 연결해 네이티브 촬영 및 실시간 녹화 상태(`videoRecordRunning`) 기반 시작/정지를 수행합니다.
  - **Rokid 펌웨어 1.28 미만**: `com.rokid.os.master.assist.server.cmd` 브로드캐스트로 자동 폴백합니다.
- **루팅 / PC 상시 연결 불필요**: 일반 APK 설치만으로 동작합니다.
- **로키드 HUD 최적화 UI**: 480×640 단색 녹색 Micro-LED HUD에 맞춰 순흑색(`#000000`) 배경 + 고대비 녹색(`#00FF66`) 아이콘 및 포커스 테두리로 제작했습니다.

---

## 사용 가이드

### 1. 컨트롤러 준비 (IINE GameBrick Mini 기준)
1. *(선택)* IINE 공식 앱을 이용해 GameBrick Mini의 **XInput 모드 방향키 방향**을 본인이 잡는 방향(예: 세로 한 손 파지 등)에 맞게 커스텀합니다.
2. 컨트롤러 뒷면 스위치를 **`C` (게임패드 / XInput 모드)** 로 맞춥니다.
3. 로키드 글래스의 **설정 → 기기 연결(블루투스)** 에서 컨트롤러를 페어링합니다.
   - *(다른 XInput 지원 컨트롤러도 동일하게 XInput 모드로 전환 후 로키드 글래스에 블루투스 페어링하면 됩니다.)*

### 2. 로키드 글래스에 APK 설치
[Releases](https://github.com/pnpcrow/rokid-game-controller/releases)에서 필요한 APK를 다운로드해 로키드 글래스에 설치합니다.

- **기본 추천 (홈 런처 아이콘 2종 — 권한 불필요, 슬립/재부팅 100% 무관)**:
  ```bash
  adb install -r RokidPhoto.apk
  adb install -r RokidVideo.apk
  ```
  설치 후 로키드 기본 홈 런처의 앱 목록에 **`사진 촬영`**, **`동영상 촬영`** 아이콘이 추가됩니다. 컨트롤러 방향키로 이동해 `A` 버튼만 누르면 바로 촬영/녹화 토글이 실행됩니다.

- **선택 설치 (A/B 길게 누르기 전역 단축키)**:
  ```bash
  adb install -r RokidABShortcut.apk
  ```
  1. 로키드 글래스 런처에서 **`촬영 단축키`** 앱을 실행합니다.
  2. **`접근성 설정 열기`** → **`로키드 촬영 단축키 (A/B 길게)`** 를 켭니다.
  3. 기본 동작:
     - **`A` 짧게**: 포커스 항목 선택 클릭 / **`A` 길게 (0.55초)**: 사진 촬영
     - **`B` 짧게**: 뒤로가기 / **`B` 길게 (0.55초)**: 동영상 녹화 시작·정지 토글
  4. 앱 설정 화면에서 `A 길게`, `B 길게`, `X 버튼`, `Y 버튼`을 각각 개별 ON/OFF 할 수 있습니다.
  5. *(참고)* 로키드 글래스 펌웨어 특성상 안경 다리를 접어 슬립에 들어가면 서드파티 접근성 서비스가 자동 종료될 수 있습니다. 이 경우에도 `RokidPhoto.apk` / `RokidVideo.apk` 홈 런처 아이콘 2종은 항상 정상 동작합니다.

---

## 소스코드 구조 & 직접 빌드

```text
.
├── shared/          # RokidCaptureBridge (Binder + Broadcast 폴백), RokidRecordingState
├── photo/           # RokidPhoto.apk (사진 촬영 런처 앱)
├── video/           # RokidVideo.apk (동영상 촬영 토글 런처 앱)
├── shortcut/        # RokidABShortcut.apk (A/B 길게 누르기 & X/Y 접근성 서비스 앱)
├── generate_icons.py
├── build_all.sh     # Android SDK (aapt2, javac, d8, zipalign, apksigner) 빌드 스크립트
└── verify_all.py    # ZIP / zipalign / v2+v3 서명 / manifest / DEX 자동 검증
```

### 빌드 요구 사항
- JDK 11 이상 (`javac`, `keytool`)
- Android SDK Build-Tools (34/35+) 및 `platforms/android-34/android.jar`
- Python 3, `zip`

### 빌드 명령어
```bash
export ANDROID_SDK_ROOT=/path/to/android-sdk
./build_all.sh
python3 verify_all.py
```
빌드가 완료되면 `dist/` 폴더에 `RokidPhoto.apk`, `RokidVideo.apk`, `RokidABShortcut.apk`가 생성됩니다.
*(릴리즈 키스토어로 서명하려면 `KEYSTORE_PATH`, `KEY_ALIAS`, `KEY_PASS` 환경변수를 지정하세요. 미지정 시 `build/debug.keystore`를 자동 생성합니다.)*

---

## English Summary

Three lightweight Android apps for **Rokid Glasses (YodaOS-Sprite)** that add native photo capture, video recording toggle, and optional A/B long-press shortcuts when using a Bluetooth **XInput game controller**:

- **Recommended controller**: **IINE GameBrick Mini (`L1161`/`L1162`)** (or any IINE controller with customizable XInput D-pad/button mapping), where XInput mode natively provides D-pad, `A` (confirm), and `B` (back) across Rokid Glasses.
- **Universal compatibility**: Works with **any Bluetooth controller supporting XInput mode** (8BitDo Micro/Zero 2, Xbox Wireless Controller, mini gamepads, etc.).
- **Apps** (download prebuilt APKs from [Releases](https://github.com/pnpcrow/rokid-game-controller/releases)):
  1. `RokidPhoto.apk` — One-tap home launcher icon for native photo capture (no permissions required).
  2. `RokidVideo.apk` — One-tap home launcher icon to start/stop native video recording using live recording state (no permissions required).
  3. `RokidABShortcut.apk` *(optional)* — Accessibility service mapping long-press `A` (0.55s) → photo, long-press `B` (0.55s) → video toggle (plus optional `X`/`Y` toggles).

---

## Acknowledgements & License

- Rokid Glasses `MasterAssistService` Binder (`IAssistServer`/`IAssistClient`) and legacy `assistserver` scene broadcast interface details are referenced from [Anezium/R08-Access-Bridge](https://github.com/Anezium/R08-Access-Bridge) (Apache License 2.0).
- Licensed under the [Apache License 2.0](LICENSE).
