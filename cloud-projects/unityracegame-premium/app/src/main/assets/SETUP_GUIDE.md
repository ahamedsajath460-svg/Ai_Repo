# Unity 3D Realistic Long Race Road + Car Control (Android)

Languages / tools: Unity Engine (C++ core) + C# scripts + Android build (Java/Kotlin handled by Unity).

---

## 1. Install
1. Unity Hub install pannunga -> Unity **6 LTS** (or 2022.3 LTS) install pannunga.
2. Install pannum bodhu **Android Build Support** (+ Android SDK & NDK, OpenJDK) check pannunga.
3. New project: **3D (URP)** template. (URP = mobile-ku nalla looking + fast.)

Scripts Unity 6 ku eluthirukku (`rb.linearVelocity`). Unity 2022 use panringa na `rb.linearVelocity` -> `rb.velocity` nu maathunga (CarController.cs la 2 idathula).
Keyboard test ku: Edit > Project Settings > Player > **Active Input Handling = Both**.

---

## 2. Scripts add pannunga
Assets/Scripts folder create panni, ippo kudutha 5 files potunga:
- `CarController.cs`
- `MobileInput.cs`
- `HoldButton.cs`
- `CameraFollow.cs`
- `RoadGenerator.cs`

---

## 3. Road (realistic look)
1. Hierarchy > 3D Object > **Cube** -> name `RoadSegment`
   - Scale: `X=12, Y=0.2, Z=50`
   - Position: `X=0, Y=-0.1, Z=25` (pivot start at Z=0 aaga, so child ah vechu parent empty la podunga)
2. Better: Empty GameObject `RoadSegmentRoot` (position 0,0,0) -> Cube ah child ah podunga, child Z position = 25.
3. Realistic asphalt: Asset Store / polyhaven.com la **free asphalt PBR texture** download -> Material la Base Map + Normal Map apply, Tiling `X=3, Y=12`.
4. Lane lines: rendu thin white Cube (Scale `0.15, 0.01, 4`) child ah vechu dashed lines. Side la yellow line.
5. Left/right side la grass terrain plane + guard rails + street light / trees (free packs).
6. `RoadSegmentRoot` ah **Prefab** ah maathunga (Project window ku drag), scene la irundhu delete pannunga.
7. Empty object `RoadGenerator` -> `RoadGenerator.cs` add -> Player = car, Road Segment Prefab = prefab, Segment Length = 50.

Realistic feel ku:
- Lighting: Directional Light, Realtime Shadows (Soft, distance 80)
- Skybox: free HDRI sky (polyhaven)
- Post Processing: Global Volume add -> Bloom, Color Adjustments, Vignette, Tonemapping (ACES)
- Fog: Window > Rendering > Lighting > Environment > Fog on

---

## 4. Car setup
1. Free car model (Asset Store: "Low Poly Car"/"Free Sports Car"; FBX/prefab) scene la podunga. Name `Car`.
2. `Car` root la **Rigidbody**: Mass `1500`, Drag `0.05`, Angular Drag `0.5`, Interpolate = Interpolate.
3. Body ku **Box Collider** (roughly car size).
4. `Car` kulla 4 empty child: `WC_FL`, `WC_FR`, `WC_RL`, `WC_RR` -> ovvoru wheel position la vechu **Wheel Collider** add:
   - Radius = wheel radius (~0.35)
   - Suspension Distance `0.2`, Spring `35000`, Damper `4500`, Target Position `0.5`
   - Forward/Sideways Friction Stiffness `1.5` (grip kammiya irundha idha increase pannunga)
5. `CarController.cs` -> Car root la add. 4 Wheel Colliders + 4 wheel meshes assign.
6. `Car` ah road start la, road mela konjam (Y=0.5) vechu spawn pannunga.
7. Main Camera -> `CameraFollow.cs` add -> Target = Car.

---

## 5. Mobile controls (UI)
1. Hierarchy > UI > **Canvas** (Canvas Scaler = Scale With Screen Size, 1920x1080, Match 0.5).
2. 5 buttons create pannunga (Image/Button):
   - Left (bottom-left), Right (next to it)
   - Gas (bottom-right), Brake (above/next to gas), Reverse (optional)
3. Ovvoru button la `HoldButton` add, `Type` select pannunga (Left/Right/Gas/Brake/Reverse).
4. Scene la empty `GameManager` -> `MobileInput` add.
   - Tilt steering venum na `Use Tilt Steering` tick pannunga.
5. EventSystem irukka check pannunga (Canvas create pannum bodhu auto vandhirum).

---

## 6. Phone la build (Android)
1. Phone la: Settings > About phone > **Build number 7 times tap** -> Developer options -> **USB debugging ON**.
2. Unity: File > **Build Profiles / Build Settings** > **Android** > Switch Platform.
3. Edit > Project Settings > Player > Android:
   - Company/Product name, **Package Name** (`com.yourname.raceroad`)
   - Minimum API Level: **24**
   - Scripting Backend: **IL2CPP**, Target Architectures: **ARM64** (tick)
   - Resolution & Presentation: Orientation = **Auto Rotation** (Landscape Left + Right mattum tick). `Assets/Editor/LandscapeBuildSettings.cs` idha auto ah set pannidum; `LandscapeSetup.cs` runtime la landscape lock pannum.
4. Graphics: Quality settings la mobile-ku "Medium" level; Shadows distance kammi.
5. Phone USB la connect -> Build Settings > Run Device la phone select -> **Build And Run**.
6. APK mattum venum na: Build -> .apk file -> phone la install.

---

## 7. Performance tips (mobile)
- Texture size max 1024 (Android Import Settings la compress ASTC)
- Realtime lights 1 mattum; baked/mixed use pannunga
- Road segments recycle aagum (RoadGenerator) -> infinite long road, memory kammi
- Target FPS: `Application.targetFrameRate = 60;` (GameManager Start la)
- Heavy post-processing off pannunga low-end phone ku

---

## 8. Next upgrades
- Speedometer UI (`Text` la `car.SpeedKmh`)
- Engine sound (AudioSource, pitch = speed based)
- Curves/hills road (spline: Unity Splines package)
- Traffic cars / obstacles, score, lap timer

---

## 9. Premium controls (auto)
`Assets/Scripts/PremiumControlsUI.cs` game start aagum bodhu premium HUD ah thaane create pannum (scene la edhuvum add panna venaam):
- Left / Right glass keycap arrows (bottom-left), Gas / Brake pedals + Reverse (bottom-right), speedometer (bottom-center)
- Press panna glow + scale animation; keyboard arrows / WASD / Space press pannalum light aagum
- Scene la already irukkura pazhaiya HoldButton UI auto ah hide aagum
- Colors / sizes maathanum na `MakeKey(...)` calls & `Cyan/Green/Red/Amber` colors `PremiumControlsUI.cs` la maathunga
