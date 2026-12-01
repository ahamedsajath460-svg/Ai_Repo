# Unity 3D Realistic Race Game (Android) - Full Guide

Ippidi than Free Fire maadhiri mobile game stack la, oru realistic 3D long race road + car control game ah phone ku build pannalaam.

---

## 1. Entha language / tool entha velai ku?

| Layer | Language / Tool | Namma project la role |
|---|---|---|
| Game logic | **C#** | Car control, camera, road generation, UI input (inga naama ezhuthura code) |
| Engine core | **C++** (Unity ullae) | Rendering, physics (PhysX), audio. Naama C++ ezhuthanum nu avasiyam illa, Unity ah use pannale pothum |
| Android platform | **Java / Kotlin** | Unity Android app ah wrap pannum. Venum na native features (vibration, sensors) ku plugin ezhuthalam |
| Engine / Editor | **Unity (URP)** | Scene, lighting, materials, build |

Simple ah: **C# la game ezhuthunga -> Unity C++ engine run pannum -> Android (Java/Kotlin) layer phone la app ah run pannum.**

---

## 2. Project structure

```
Assets/
  Scripts/
    CarController.cs
    MobileInput.cs
    HoldButton.cs
    CameraFollow.cs
    RoadGenerator.cs
  Prefabs/
    RoadSegmentRoot.prefab
    Car.prefab
  Materials/ (asphalt, lane lines, grass)
  Scenes/
    RaceScene.unity
```

---

## 3. Setup steps

1. **Unity Hub** install -> **Unity 6 LTS** install (Android Build Support + SDK + NDK + OpenJDK tick pannunga).
2. New project: **3D (URP)**.
3. Edit > Project Settings > Player > **Active Input Handling = Both** (keyboard la test panna).
4. `Assets/Scripts` la keela irukka 5 scripts create pannunga.
5. Road, Car, UI setup (section 4, 5, 6) follow pannunga.
6. Android build (section 8).

> Unity 2022 use panna `rb.linearVelocity` -> `rb.velocity` nu maathunga.

---

## 4. Scripts (C#)

### CarController.cs
Car ah gas / brake / steer pannum. WheelCollider based.

```csharp
using UnityEngine;

[RequireComponent(typeof(Rigidbody))]
public class CarController : MonoBehaviour
{
    [Header("Wheel Colliders")]
    public WheelCollider frontLeftCollider;
    public WheelCollider frontRightCollider;
    public WheelCollider rearLeftCollider;
    public WheelCollider rearRightCollider;

    [Header("Wheel Meshes (visual)")]
    public Transform frontLeftMesh;
    public Transform frontRightMesh;
    public Transform rearLeftMesh;
    public Transform rearRightMesh;

    [Header("Driving")]
    public float motorTorque = 1800f;
    public float brakeTorque = 4000f;
    public float maxSteerAngle = 30f;
    public float maxSpeedKmh = 180f;
    public float highSpeedSteerFactor = 0.35f;
    public Vector3 centerOfMass = new Vector3(0f, -0.5f, 0.1f);

    [Header("Stability")]
    public float downforce = 50f;

    Rigidbody rb;
    float currentSteer;

    public float SpeedKmh => rb.linearVelocity.magnitude * 3.6f;

    void Awake()
    {
        rb = GetComponent<Rigidbody>();
        rb.centerOfMass = centerOfMass;
    }

    void FixedUpdate()
    {
        float throttle = MobileInput.Throttle;
        float steerInput = MobileInput.Steer;
        float brake = MobileInput.Brake;

#if UNITY_EDITOR || UNITY_STANDALONE
        if (Mathf.Abs(throttle) < 0.01f) throttle = Input.GetAxis("Vertical");
        if (Mathf.Abs(steerInput) < 0.01f) steerInput = Input.GetAxis("Horizontal");
        if (Input.GetKey(KeyCode.Space)) brake = 1f;
#endif

        float speed = SpeedKmh;

        float torque = (speed < maxSpeedKmh) ? throttle * motorTorque : 0f;
        rearLeftCollider.motorTorque = torque;
        rearRightCollider.motorTorque = torque;

        float b = brake * brakeTorque;
        frontLeftCollider.brakeTorque = b;
        frontRightCollider.brakeTorque = b;
        rearLeftCollider.brakeTorque = b;
        rearRightCollider.brakeTorque = b;

        float steerLimit = Mathf.Lerp(maxSteerAngle, maxSteerAngle * highSpeedSteerFactor,
                                      Mathf.Clamp01(speed / maxSpeedKmh));
        float targetSteer = steerInput * steerLimit;
        currentSteer = Mathf.Lerp(currentSteer, targetSteer, 8f * Time.fixedDeltaTime);
        frontLeftCollider.steerAngle = currentSteer;
        frontRightCollider.steerAngle = currentSteer;

        rb.AddForce(-transform.up * downforce * rb.linearVelocity.magnitude);

        UpdateWheelPose(frontLeftCollider, frontLeftMesh);
        UpdateWheelPose(frontRightCollider, frontRightMesh);
        UpdateWheelPose(rearLeftCollider, rearLeftMesh);
        UpdateWheelPose(rearRightCollider, rearRightMesh);
    }

    void UpdateWheelPose(WheelCollider col, Transform mesh)
    {
        if (mesh == null) return;
        col.GetWorldPose(out Vector3 pos, out Quaternion rot);
        mesh.SetPositionAndRotation(pos, rot);
    }
}
```

### MobileInput.cs
Touch buttons / tilt input ah central ah store pannum.

```csharp
using UnityEngine;

public class MobileInput : MonoBehaviour
{
    public static float Throttle;
    public static float Steer;
    public static float Brake;

    [Header("Tilt steering (phone accelerometer)")]
    public bool useTiltSteering = false;
    public float tiltSensitivity = 2.5f;

    public static float ButtonLeft, ButtonRight, ButtonGas, ButtonReverse, ButtonBrake;

    void Update()
    {
        float steer = ButtonRight - ButtonLeft;

        if (useTiltSteering)
            steer = Mathf.Clamp(Input.acceleration.x * tiltSensitivity, -1f, 1f);

        Steer = Mathf.Lerp(Steer, steer, 12f * Time.deltaTime);
        Throttle = ButtonGas - ButtonReverse;
        Brake = ButtonBrake;
    }
}
```

### HoldButton.cs
UI button la finger hold pannumbodhu input anuppum.

```csharp
using UnityEngine;
using UnityEngine.EventSystems;

public enum CarButtonType { Left, Right, Gas, Reverse, Brake }

public class HoldButton : MonoBehaviour, IPointerDownHandler, IPointerUpHandler, IPointerExitHandler
{
    public CarButtonType type;

    public void OnPointerDown(PointerEventData e) => Set(1f);
    public void OnPointerUp(PointerEventData e) => Set(0f);
    public void OnPointerExit(PointerEventData e) => Set(0f);

    void OnDisable() => Set(0f);

    void Set(float v)
    {
        switch (type)
        {
            case CarButtonType.Left: MobileInput.ButtonLeft = v; break;
            case CarButtonType.Right: MobileInput.ButtonRight = v; break;
            case CarButtonType.Gas: MobileInput.ButtonGas = v; break;
            case CarButtonType.Reverse: MobileInput.ButtonReverse = v; break;
            case CarButtonType.Brake: MobileInput.ButtonBrake = v; break;
        }
    }
}
```

### CameraFollow.cs
Car pinnaadi smooth ah follow pannum camera.

```csharp
using UnityEngine;

public class CameraFollow : MonoBehaviour
{
    public Transform target;
    public Vector3 offset = new Vector3(0f, 3.5f, -8f);
    public float positionSmooth = 5f;
    public float rotationSmooth = 6f;
    public float lookHeight = 1.2f;

    void LateUpdate()
    {
        if (target == null) return;

        Vector3 desiredPos = target.TransformPoint(offset);
        transform.position = Vector3.Lerp(transform.position, desiredPos, positionSmooth * Time.deltaTime);

        Vector3 lookPoint = target.position + Vector3.up * lookHeight;
        Quaternion desiredRot = Quaternion.LookRotation(lookPoint - transform.position);
        transform.rotation = Quaternion.Slerp(transform.rotation, desiredRot, rotationSmooth * Time.deltaTime);
    }
}
```

### RoadGenerator.cs
Endless long road. Pinnaadi pogura segments ah munnaadi mathi use pannum (phone ku performance nalla irukkum).

```csharp
using System.Collections.Generic;
using UnityEngine;

public class RoadGenerator : MonoBehaviour
{
    public Transform player;
    public GameObject roadSegmentPrefab;
    public float segmentLength = 50f;
    public int segmentsAhead = 8;
    public int segmentsBehind = 2;

    readonly Queue<GameObject> segments = new Queue<GameObject>();
    float nextSpawnZ;

    void Start()
    {
        nextSpawnZ = -segmentsBehind * segmentLength;
        int total = segmentsAhead + segmentsBehind;
        for (int i = 0; i < total; i++) SpawnSegment();
    }

    void Update()
    {
        if (player == null) return;

        GameObject oldest = segments.Peek();
        if (player.position.z - oldest.transform.position.z > segmentLength * (segmentsBehind + 1))
        {
            segments.Dequeue();
            oldest.transform.position = new Vector3(0f, 0f, nextSpawnZ);
            nextSpawnZ += segmentLength;
            segments.Enqueue(oldest);
        }
    }

    void SpawnSegment()
    {
        GameObject seg = Instantiate(roadSegmentPrefab, new Vector3(0f, 0f, nextSpawnZ), Quaternion.identity, transform);
        segments.Enqueue(seg);
        nextSpawnZ += segmentLength;
    }
}
```

---

## 5. Road + realistic look

1. Empty `RoadSegmentRoot` (0,0,0) create pannunga. Adhukku child ah **Cube**: Scale `12, 0.2, 50`, Position `0, -0.1, 25` (so pivot road oda start la irukkum).
2. Free **asphalt PBR texture** (polyhaven.com / Asset Store) -> Material -> Base Map + Normal Map, Tiling `3 x 12`.
3. Lane lines: thin white Cubes (`0.15, 0.01, 4`) dashed ah, sides la yellow line.
4. Side la grass, guard rails, trees, street lights (free packs).
5. `RoadSegmentRoot` ah **Prefab** ah maathi scene la irundhu delete pannunga.
6. Empty `RoadGenerator` object -> `RoadGenerator.cs` add -> Player = Car, Prefab = RoadSegmentRoot, Segment Length = 50.

**Realistic feel ku:**
- Directional Light + Soft Shadows (distance ~80)
- Free HDRI skybox
- Global Volume: Bloom, Color Adjustments, Vignette, Tonemapping (ACES)
- Fog ON (Window > Rendering > Lighting > Environment)

---

## 6. Car setup

1. Free car model (FBX / prefab) -> scene la `Car`.
2. Car root: **Rigidbody** Mass `1500`, Drag `0.05`, Angular Drag `0.5`, Interpolate.
3. Body ku **Box Collider**.
4. 4 empty child objects (`WC_FL`, `WC_FR`, `WC_RL`, `WC_RR`) wheel positions la -> **Wheel Collider**:
   - Radius ~0.35, Suspension Distance 0.2, Spring 35000, Damper 4500
   - Friction Stiffness 1.5
5. `CarController.cs` add -> 4 colliders + 4 wheel meshes assign.
6. Main Camera -> `CameraFollow.cs` -> Target = Car.

---

## 7. Mobile UI controls

1. UI > Canvas (Scale With Screen Size, 1920x1080).
2. Buttons: Left, Right (bottom-left), Gas, Brake (bottom-right), Reverse (optional).
3. Ovvoru button ku `HoldButton` add -> Type set.
4. `GameManager` empty object -> `MobileInput` add (tilt venum na tick).
5. EventSystem scene la irukka check pannunga.

---

## 8. Android build

1. Phone: Settings > About phone > Build number 7 times tap -> Developer options -> **USB debugging ON**.
2. Unity: File > Build Profiles > **Android** > Switch Platform.
3. Project Settings > Player > Android:
   - Package Name: `com.yourname.raceroad`
   - Min API Level: **24**
   - Scripting Backend: **IL2CPP**, Architecture: **ARM64**
   - Orientation: **Auto Rotation (Landscape Left + Right only)** - auto set by `Assets/Editor/LandscapeBuildSettings.cs`
4. Phone ah USB la connect -> **Build And Run**.
5. APK mattum venum na Build pannitu .apk phone la install pannunga.

---

## 9. Java/Kotlin part (optional)

Normally Unity thaane Android layer ah handle pannum. Android-specific feature venum na C# la irundhu Android Java API ah direct ah call panna mudiyum. Example: phone vibration (crash feel ku).

```csharp
using UnityEngine;

public static class AndroidHaptics
{
    public static void Vibrate(long ms = 80)
    {
#if UNITY_ANDROID && !UNITY_EDITOR
        using (var unityPlayer = new AndroidJavaClass("com.unity3d.player.UnityPlayer"))
        using (var activity = unityPlayer.GetStatic<AndroidJavaObject>("currentActivity"))
        using (var vibrator = activity.Call<AndroidJavaObject>("getSystemService", "vibrator"))
        {
            vibrator.Call("vibrate", ms);
        }
#endif
    }
}
```

Idhukku AndroidManifest la `<uses-permission android:name="android.permission.VIBRATE" />` venum (Unity Android la usually already irukkum, illana add pannunga).
Periya custom feature venum na Kotlin/Java la oru `.aar` plugin ezhuthi `Assets/Plugins/Android` la podalaam.

---

## 10. Performance tips (mobile)

- Textures max 1024, ASTC compression
- Realtime light 1 mattum
- `Application.targetFrameRate = 60;` (GameManager Start la)
- Heavy post-processing low-end phone ku off pannunga
- Road segments recycle aagura-naala memory kammi

## 11. Next upgrades

- Speedometer UI (`car.SpeedKmh`)
- Engine sound (AudioSource pitch = speed)
- Curved / hill roads (Unity Splines)
- Traffic cars, score, lap timer

---

## 10. GitHub Actions la APK build
1. Pudhu GitHub repo create pannunga. Intha ZIP-ah repo root-la upload pannunga (peyar `UnityRaceGame...zip` nu start aaganum).
2. `.github/workflows/build-apk.yml` file create panni workflow content paste pannunga.
3. Settings > Secrets and variables > Actions la 3 secrets: `UNITY_LICENSE` (`.ulf` file full content), `UNITY_EMAIL`, `UNITY_PASSWORD`.
   `.ulf` eduka: PC la Unity Hub > Preferences > Licenses > Add > Get a free personal license. Windows path: `C:\ProgramData\Unity\Unity_lic.ulf`
4. Actions > Build APK > Run workflow. APK: Releases / Artifacts.

`Assets/Editor/CIBuild.cs` scene (road, car, camera) ah auto ah create pannum. Unga own `Assets/Scenes/RaceScene.unity` irundha athaiye use pannum.
