# 0030 · Calls in the F-Droid build

Date: 2026-10-25, spike 2026-10-27, inclusion policy checked 2026-11-28 · Status: decided by the owner on 2026-10-25
("check Telegram or other Telegram clients, and do the same"): **no build without calls**. F-Droid's build keeps calls,
with the call engine built from source, as the Telegram clients on F-Droid do. The proposal of a
`-Ppingogram.calls=false` build is withdrawn. **F-Droid is not pursued for now** (owner, 2026-11-29; revisited in
January 2027, see "Decision on the submission").

## Context

F-Droid's main repository builds every app from source and accepts no prebuilt binaries
(https://f-droid.org/docs/Inclusion_Policy/). Pingogram's call engine, NTgCalls (`docs/adr/0015-call-media-engine.md`),
builds against prebuilt libraries its `version.properties` pins (`.github/workflows/ntgcalls.yml`):

- WebRTC, from `pytgcalls/webrtc-build`, itself built from a Chromium checkout;
- Chromium's clang and libc++;
- FFmpeg, OpenH264 and Boost.

The GitHub releases are not affected: they ship the APKs the release workflow builds, with calls.

### What the Telegram clients on F-Droid do

The two Telegram clients F-Droid builds keep their calls. Each carries the sources of its call engine and of WebRTC
in its own repository, and F-Droid compiles them with the NDK.

- **Telegram FOSS** (`org.telegram.messenger`, no longer maintained) and its fork **Mercurygram**
  (`it.belloworld.mercurygram`, fdroiddata `metadata/it.belloworld.mercurygram.yml`):
  - they build Telegram's own sources, whose `TMessagesProj/jni` holds tgcalls and a trimmed WebRTC tree;
  - the recipe deletes nothing of it but scans it (`scandelete: TMessagesProj/jni`), with
    `QUIET_NATIVE_BUILD=true` so Gradle builds the native code.
- **Telegram X** (`org.thunderdog.challegram`, GPL-3.0, on TDLib like Pingogram, fdroiddata
  `metadata/org.thunderdog.challegram.yml`):
  - `submodules: true` and `./scripts/setup.sh --skip-sdk-setup` with NDK r27d;
  - its `app/jni/tgvoip` holds tgcalls with WebRTC under `third_party/webrtc`;
  - the recipe only removes WebRTC's tests (`rm: app/jni/tgvoip/third_party/webrtc/test`) and scans `app/jni`,
    `thirdparty` and `tdlib`.

Neither ships a build without calls.

## Decision

- **F-Droid's build has calls**, with nothing left out by a build flag. No `pingogram.calls` property, no build without
  `:feature:calls`.
- **The call engine is built from source for it.** NTgCalls cannot be built so today: its WebRTC needs a Chromium
  checkout (tens of GB), Chromium's own toolchain and hours per ABI, which F-Droid's build server does not offer.
  Pingogram takes Telegram X's route instead:
  - WebRTC as a trimmed source tree in the repository (a submodule), compiled with the NDK and CMake, as tgcalls'
    trees are;
  - built from source in the release workflow as well, so GitHub's and F-Droid's APKs come from the same sources;
  - FFmpeg and OpenH264 from their sources the same way.
- **Which engine builds on it.** Two ways, chosen by a spike (below):
  1. NTgCalls, built against that WebRTC tree instead of its prebuilt one, keeping today's engine and its patches
     (`tools/ntgcalls/`);
  2. tgcalls, as Telegram X uses it, behind the same `CallEngine` and `GroupCallSession` seams of `:feature:calls`,
     with no change to the screens.

  Whichever builds with the NDK alone, within F-Droid's limits, and keeps 1:1 video, voice chats, live streams,
  screen sharing and conference calls, becomes the engine for every build.
- **Until then** the F-Droid submission waits, and the recipe's TODO on NTgCalls says why. Outside the app stores,
  Pingogram installs from the GitHub releases, with calls; IzzyOnDroid is not pursued (owner, 2026-11-25).

## What the engines need (research, 2026-10-25)

- **Telegram X** (`.gitmodules`, `app/jni/tgvoip/BuildWebRTC.cmake`):
  - WebRTC is a submodule (`TGX-Android/webrtc`, branch `production`, from Telegram iOS's tree). About 1,300 files
    are listed by hand in CMake and compiled with the NDK; no gn or ninja.
  - VP8 and VP9 come from libvpx, H.264 from OpenH264. libvpx, OpenH264, FFmpeg, abseil, usrsctp and libsrtp are all
    submodules built from source. tgcalls is its own submodule, with group calls (`GroupInstanceCustomImpl`) and
    screen capture.
  - The source list compiles WebRTC's frame transformer delegates (audio and video, sending and receiving) and the
    frame decryptor; it leaves out desktop capture. (The first reading of 2026-10-25 had missed them; corrected by the
    spike.)
  - F-Droid builds it as Telegram X FOSS: NDK r27d, a 5 h `timeout`, `arm64-v8a` only, a 70 MiB APK.
- **NTgCalls** (`cmake/FindWebRTC.cmake`, `FindClang.cmake`, `FindLibCXX.cmake`, `FindFFmpeg.cmake`):
  - It always downloads WebRTC M152 from `pytgcalls/webrtc-build`, which runs gn and ninja on a Chromium checkout. It
    also downloads Chromium's clang and libc++ and a prebuilt FFmpeg.
  - Its one hook is an imported target `WebRTC::webrtc` defined before it looks, which skips the download.
  - On Android it needs WebRTC's frame transformer (for conference calls), FFmpeg, and WebRTC's Java SDK. It does not
    need desktop capture or OpenH264.
- So route 1 means a WebRTC M152 built with the NDK alone, the NDK's clang and libc++ in place of Chromium's, and
  FFmpeg from source. Route 2 means an older WebRTC than NTgCalls uses, whose frame transformer is compiled, but
  whose tgcalls has not been checked for Telegram's conference calls (`docs/adr/0025-conference-calls.md`).

## The spike, before any engine change

1. Build Telegram X's tgcalls and WebRTC tree for `arm64-v8a`, `armeabi-v7a` and `x86_64` with NDK r28 (16 KB pages,
   `docs/TDLIB.md`), in a CI job. Measure:
   - the build time and disk use;
   - the size of the libraries against `libntgcalls.so` (20.5 MB on `arm64-v8a`), against the APK budget of
     `docs/PERFORMANCE.md` §1, which has 1.8 MB left.
2. Try NTgCalls' CMake build against that tree. Note what NTgCalls uses of WebRTC that the trimmed tree lacks:
   screen capture, the external encryption of conference calls, H.264.
3. Write the result into this ADR, choose the engine, and plan the change in small PRs.

## The spike's result (2026-10-27)

`.github/workflows/fdroid-calls-spike.yml`, run 40589378332, on GitHub's `ubuntu-24.04` runner (4 cores, 16 GB of
memory). It built Telegram X FOSS 0.28.11.1800 (`AmanoTeam/Telegram-X-FOSS` at `807947f`, the repository and commit
fdroiddata's recipe builds) as that recipe does: NDK r27d, its submodules, `./scripts/setup.sh --skip-sdk-setup`, then
`assembleMarshmallowArm64Release`. Its WebRTC is `TGX-Android/webrtc` at `6ecff4f` (from `ali-fareed/webrtc`
`e3dfe44`, Telegram iOS's tree), its tgcalls `332e581`.

**Step 1, Telegram X's engine from source: it builds.**

| | |
|---|---|
| Clone with submodules | 3 min 34 s, 6.2 GB |
| ... of which `app/jni/tgvoip` (tgcalls, WebRTC and their dependencies) | 2.6 GB |
| ... of which Chromium's `base` and `third_party` (`webrtc_deps`) | 2.3 GB |
| ... of which WebRTC's own tree | 116 MB |
| `setup.sh` (FFmpeg, libvpx, OpenSSL, the other native dependencies, for every ABI) | about 3 min |
| Release build of `arm64-v8a` (the native code and the app) | 34 min 53 s, exit status 0 |
| Build tree | 2.8 GB |
| `libtgcallsjni.so` (tgcalls, WebRTC, libvpx, OpenH264, stripped) | **14.3 MB**, against `libntgcalls.so`'s 20.5 MB |
| The APK (`arm64-v8a`, with Telegram X's own TDLib at 32.9 MB) | 70.1 MB |

So F-Droid's build server already does this for Telegram X: within its 5 h timeout with half an hour to spare per ABI,
about 9 GB of disk per ABI, nothing downloaded prebuilt. What it needs beyond the NDK: `cmake`, `gperf`,
`build-essential`, `automake` and `libtool`, as the recipe installs. Not measured yet: `armeabi-v7a` and `x86_64`
(the workflow's `flavors` input, `MarshmallowArm32 MarshmallowX64`), and NDK r28 for 16 KB pages (its `ndk` input,
`28.2.13676358`); Telegram X's recipe builds `arm64-v8a` only.

**Step 2, NTgCalls against that tree: close, not as it is.** Of the 141 WebRTC headers NTgCalls 3.0.5 includes, the
tree lacks 6, all from WebRTC versions after it:

- `api/audio/builtin_audio_processing_builder.h`
- `api/video/adapted_video_track_source.h`
- `pc/codec_vendor.h`
- `pc/sdp_payload_type_suggester.h`
- `rtc_base/base64.h`
- `rtc_base/crypto_random.h`

What Pingogram's calls need is there: the frame transformer and frame encryptor interfaces (conference calls' external
encryption), H.264, and the Android SDK's `ScreenCapturerAndroid` (screen sharing). `modules/desktop_capture` is in the
tree but not compiled, which Android does not need. The missing headers mark APIs that moved or were split out since
the tree's version; how much of NTgCalls' code uses them beyond the includes is what compiling it would tell.

**Verdict: feasible.** Building a call engine and WebRTC from source with the NDK alone, within F-Droid's limits, is
shown by Telegram X's build, and it comes out 6 MB smaller than NTgCalls' library. What remains open is which engine,
and that is the next step, not a guess:

1. **NTgCalls compiled against a source-built WebRTC** (route 1), by its imported-target hook (`WebRTC::webrtc`),
   first against Telegram X's tree with the 6 gaps patched, counting what else fails to compile. A short list keeps
   NTgCalls, its patches (`tools/ntgcalls/`) and every call feature as they are. A long one means a trimmed M152 tree
   with CMake source lists of its own, kept by hand per WebRTC milestone as Telegram X does.
2. **tgcalls** (route 2) only if route 1 fails: it builds today, but takes every call feature through a new engine
   behind `CallEngine` and `GroupCallSession`, and conference calls are unchecked.

Nothing of Pingogram's build changed: the spike workflow builds and ships nothing. The submission keeps waiting for
the engine.

## F-Droid's inclusion policy, checked before the engine work (2026-11-28)

The owner asked for this check before weeks of engine work. F-Droid's pages as they read on 2026-11-28
(https://f-droid.org/docs/Inclusion_Policy/, `Anti-Features`, `Build_Metadata_Reference`, `Reproducible_Builds`),
against the repository and fdroiddata's Telegram recipes.

**Could stop the submission, each waiting for the owner:**

1. **The Telegram API values become public.** "F-Droid does not sign up for any API keys. Even if provided by a third
   party, we include them in both binary and source code releases." So `api_id` and `api_hash` must be in the source
   or in the public recipe. `CLAUDE.md` hard rule 1 forbids both today, and there is no secret-based way round it on
   F-Droid. The Telegram clients there carry theirs in clear text (Mercurygram's recipe writes `APP_ID` and
   `APP_HASH` into `API_KEYS` in `prebuild`; Telegram FOSS's the same). Telegram's terms ask for one's own `api_id`
   ("You must obtain your own api_id for your application", https://core.telegram.org/api/terms) and do not say the
   hash must stay secret; it is in every APK anyway. The risk is that a published `api_id` is used by others and
   Telegram limits or blocks it, for every build that shares it. The choice: an exception to rule 1 for F-Droid's
   recipe with the release `api_id`; a second `api_id` for the F-Droid build only (my.telegram.org gives one per
   Telegram account, so a second account; not checked whether Telegram's terms allow two for one app); or no F-Droid
   listing.
2. **Three months of development.** "The application should have been actively developed for at least 3 months",
   unless it "has been proven to have some users" or "the author has been maintaining other apps on F-Droid". The
   first release is 0.1.0 of 2026-10-18 (`CHANGELOG.md`), so mid-January 2027 at the earliest without an exception.
   It sets no limit the engine work would not take anyway.
3. **No prebuilt binaries** ("All binary dependencies including JAR files must originate either from source
   compilation or Debian repository downloads"): the known blocker this ADR is about. `PrebuiltAar` downloads TDLib's
   and NTgCalls' AARs from GitHub releases in Kotlin, which F-Droid's scanner does not read, so the recipe must always
   set `pingogram.tdlib.aar` and `pingogram.ntgcalls.aar` to libraries it built.

**Need work or a decision, none a stop:**

- **Anti-features must be declared** ("Apps which fail to rebuild … or contain undisclosed anti-features will receive
  a rejection"): `NonFreeNet` ("Relies on Telegram's servers", as Telegram X's recipe) and `Ads`, since Telegram's
  terms require sponsored messages in channels and Pingogram shows them (`REQUIREMENTS.md` §2); Mercurygram's recipe
  declares both ("Displays advertisements in channels, bot chats, and search"). The listing shows them as warnings.
- **Signing.** F-Droid signs with its own key, so a phone cannot move between F-Droid's build and the others
  (`docs/STORES.md` §1: every build carries the owner's release key) without reinstalling. The way round is a
  reproducible build published with the owner's signature (`Binaries:` and `AllowedAPKSigningKeys`): "Publishing only
  takes place if there is a proper match". That needs F-Droid's native TDLib and WebRTC builds to come out byte for
  byte as CI's, which embedded build paths and build ids make hard, and an AGP `dependenciesInfo` block with
  `includeInApk = false` (none today), whose signing block F-Droid rejects in developer-signed APKs.
- **Version codes.** F-Droid reads versions by pattern and runs no Gradle code; `PingogramVersion` computes the code,
  so automatic updates need a `VercodeOperation` in the recipe (Telegram X's: `1000 * %c + 202`).
- **Build time per ABI.** The default timeout is 2 h ("0 means no limit"); Telegram X's recipe sets 5 h
  (`timeout: 18000`) and builds `arm64-v8a` only. Pingogram's three ABIs are three builds of TDLib and WebRTC each.
  F-Droid publishes no figures for its build machines.
- **NDK r28b.** F-Droid's documentation lists no versions; a build log of 2026-05-05 shows r28c
  (https://monitor.f-droid.org/builds/log/com.amanoteam.kurt/7). The recipe should name the NDK the release workflow
  uses once both are r28c or later.
- **Before submitting**: `fdroid scanner` and `fdroid build` run locally on the recipe, to see whether the scanner
  flags the `gms` flavor's Firebase dependencies (declared as `"gmsImplementation"(…)`) or the Google Services plugin,
  which every flavor applies to the classpath.

**No obstacle:** the license (F-Droid follows the DFSG, FSF and OSI lists; the GPL FAQ itself suggests a section 7
permission for this case, and F-Droid's pages say nothing against one); a `gms` flavor beside `foss` in the same
repository (F-Droid asks for exactly that); the repositories (`google()`, `mavenCentral()`, the Gradle plugin portal);
the Gradle wrapper's jar, which the scanner removes; no tracking; the name (Telegram's terms: "the title of your app
must not include the word 'Telegram'"); fastlane metadata. Reproducible builds are not required. F-Droid opposes
Google's developer verification (open letter, 2026-02-24) but has not changed its inclusion policy for it. The TDLib
AAR is not in the repository (`core/tdlib/libs/` is git-ignored).

### Decision on the submission (owner, 2026-11-29)

- **F-Droid's main repository is not pursued for now.** Its policy would make the Telegram API values public, which
  `CLAUDE.md` rule 1 forbids, and it asks for three months of development history first.
- **No engine spike**: neither route above is tried, and the call engine stays NTgCalls with its prebuilt WebRTC
  (`docs/adr/0015-call-media-engine.md`). The draft recipe stays a draft.
- **Revisited in January 2027**, when the three months have passed: the API values, then the engine.

## Consequences

- No second build configuration: the F-Droid build is the `foss` build.
- Building WebRTC from source adds a long native build to the release workflow, cached per commit as TDLib's is.
- No F-Droid listing until the decision is revisited in January 2027; until then Pingogram installs from the GitHub
  releases and the other stores (`docs/STORES.md`).
