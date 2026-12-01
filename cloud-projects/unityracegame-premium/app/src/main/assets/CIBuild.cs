#if UNITY_EDITOR
using System;
using System.IO;
using UnityEditor;
using UnityEditor.Build;
using UnityEditor.Build.Reporting;
using UnityEditor.SceneManagement;
using UnityEngine;

/// <summary>
/// Used by GitHub Actions. The project has scripts only, so this creates a simple
/// race scene (road, car, camera, light) and then builds the Android APK.
/// If Assets/Scenes/RaceScene.unity already exists (your own scene), it is used as it is.
/// </summary>
public static class CIBuild
{
    const string ScenePath = "Assets/Scenes/RaceScene.unity";
    const string GenDir = "Assets/Generated";

    public static void BuildAndroid()
    {
        if (!File.Exists(ScenePath)) CreateScene();

        PlayerSettings.companyName = "RaceStudio";
        PlayerSettings.productName = "Race Road";
        PlayerSettings.SetApplicationIdentifier(NamedBuildTarget.Android, "com.racestudio.raceroad");
        PlayerSettings.SetScriptingBackend(NamedBuildTarget.Android, ScriptingImplementation.IL2CPP);
        PlayerSettings.Android.targetArchitectures = AndroidArchitecture.ARM64;
        PlayerSettings.Android.minSdkVersion = AndroidSdkVersions.AndroidApiLevel24;
        PlayerSettings.defaultInterfaceOrientation = UIOrientation.AutoRotation;
        PlayerSettings.allowedAutorotateToPortrait = false;
        PlayerSettings.allowedAutorotateToPortraitUpsideDown = false;
        PlayerSettings.allowedAutorotateToLandscapeLeft = true;
        PlayerSettings.allowedAutorotateToLandscapeRight = true;
        EditorUserBuildSettings.buildAppBundle = false;

        string output = Arg("-customBuildPath") ?? "build/Android/RaceRoad.apk";
        if (!output.EndsWith(".apk")) output += ".apk";
        Directory.CreateDirectory(Path.GetDirectoryName(output));

        BuildReport report = BuildPipeline.BuildPlayer(new BuildPlayerOptions
        {
            scenes = new[] { ScenePath },
            locationPathName = output,
            target = BuildTarget.Android,
            options = BuildOptions.None
        });

        bool ok = report.summary.result == BuildResult.Succeeded;
        Debug.Log("CIBuild result: " + report.summary.result + " -> " + output);
        EditorApplication.Exit(ok ? 0 : 1);
    }

    static string Arg(string name)
    {
        string[] args = Environment.GetCommandLineArgs();
        int i = Array.IndexOf(args, name);
        return i >= 0 && i + 1 < args.Length ? args[i + 1] : null;
    }

    static void CreateScene()
    {
        Directory.CreateDirectory("Assets/Scenes");
        Directory.CreateDirectory(GenDir);
        AssetDatabase.Refresh();
        var scene = EditorSceneManager.NewScene(NewSceneSetup.EmptyScene, NewSceneMode.Single);

        Material asphalt = Mat("Asphalt", new Color(0.16f, 0.16f, 0.18f));
        Material white = Mat("White", Color.white);
        Material yellow = Mat("Yellow", new Color(1f, 0.75f, 0.1f));
        Material grass = Mat("Grass", new Color(0.18f, 0.42f, 0.16f));
        Material rail = Mat("Rail", new Color(0.65f, 0.68f, 0.72f));
        Material paint = Mat("Paint", new Color(0.85f, 0.08f, 0.1f));
        Material dark = Mat("Dark", new Color(0.05f, 0.05f, 0.06f));

        // road piece (50 m, pivot at its start)
        var seg = new GameObject("RoadSegmentRoot");
        Box(seg, "Road", new Vector3(0, -0.1f, 25), new Vector3(12, 0.2f, 50), asphalt, true);
        for (int i = 0; i < 5; i++)
            Box(seg, "Dash", new Vector3(0, 0.01f, 5 + i * 10), new Vector3(0.15f, 0.01f, 4), white, false);
        foreach (float side in new[] { -1f, 1f })
        {
            Box(seg, "Line", new Vector3(side * 5.6f, 0.01f, 25), new Vector3(0.15f, 0.01f, 50), yellow, false);
            Box(seg, "Rail", new Vector3(side * 6.15f, 0.4f, 25), new Vector3(0.3f, 0.8f, 50), rail, true);
            Box(seg, "Grass", new Vector3(side * 36f, -0.25f, 25), new Vector3(60, 0.2f, 50), grass, false);
            Box(seg, "Post", new Vector3(side * 8f, 2f, 25), new Vector3(0.25f, 4f, 0.25f), white, false);
        }
        GameObject prefab = PrefabUtility.SaveAsPrefabAsset(seg, GenDir + "/RoadSegment.prefab");
        UnityEngine.Object.DestroyImmediate(seg);

        // car
        var car = new GameObject("Car");
        car.transform.position = new Vector3(2.5f, 0.8f, 0f);
        var rb = car.AddComponent<Rigidbody>();
        rb.mass = 1500f;
        rb.interpolation = RigidbodyInterpolation.Interpolate;
        var body = car.AddComponent<BoxCollider>();
        body.center = new Vector3(0, 0.35f, 0);
        body.size = new Vector3(1.8f, 0.6f, 4f);
        Box(car, "Body", new Vector3(0, 0.3f, 0), new Vector3(1.8f, 0.5f, 4f), paint, false);
        Box(car, "Cabin", new Vector3(0, 0.78f, -0.3f), new Vector3(1.5f, 0.48f, 1.9f), dark, false);

        var ctl = car.AddComponent<CarController>();
        ctl.frontLeftCollider = Wheel(car, "FL", -0.9f, 1.35f, dark, out ctl.frontLeftMesh);
        ctl.frontRightCollider = Wheel(car, "FR", 0.9f, 1.35f, dark, out ctl.frontRightMesh);
        ctl.rearLeftCollider = Wheel(car, "RL", -0.9f, -1.35f, dark, out ctl.rearLeftMesh);
        ctl.rearRightCollider = Wheel(car, "RR", 0.9f, -1.35f, dark, out ctl.rearRightMesh);

        new GameObject("GameManager").AddComponent<MobileInput>();

        var road = new GameObject("RoadGenerator").AddComponent<RoadGenerator>();
        road.player = car.transform;
        road.roadSegmentPrefab = prefab;
        road.segmentLength = 50f;

        var camGO = new GameObject("Main Camera");
        camGO.tag = "MainCamera";
        camGO.transform.position = new Vector3(2.5f, 4.3f, -8f);
        var cam = camGO.AddComponent<Camera>();
        cam.clearFlags = CameraClearFlags.SolidColor;
        Color sky = new Color(0.55f, 0.72f, 0.9f);
        cam.backgroundColor = sky;
        cam.farClipPlane = 500f;
        camGO.AddComponent<AudioListener>();
        camGO.AddComponent<CameraFollow>().target = car.transform;

        var sun = new GameObject("Sun").AddComponent<Light>();
        sun.type = LightType.Directional;
        sun.intensity = 1.1f;
        sun.shadows = LightShadows.Soft;
        sun.transform.rotation = Quaternion.Euler(50f, -30f, 0f);

        RenderSettings.ambientMode = UnityEngine.Rendering.AmbientMode.Flat;
        RenderSettings.ambientLight = new Color(0.45f, 0.48f, 0.55f);
        RenderSettings.fog = true;
        RenderSettings.fogColor = sky;
        RenderSettings.fogMode = FogMode.Linear;
        RenderSettings.fogStartDistance = 80f;
        RenderSettings.fogEndDistance = 350f;

        EditorSceneManager.SaveScene(scene, ScenePath);
        AssetDatabase.SaveAssets();
    }

    static Material Mat(string name, Color color)
    {
        var m = new Material(Shader.Find("Standard")) { color = color };
        AssetDatabase.CreateAsset(m, GenDir + "/" + name + ".mat");
        return m;
    }

    static GameObject Box(GameObject parent, string name, Vector3 pos, Vector3 scale, Material mat, bool solid)
    {
        var go = GameObject.CreatePrimitive(PrimitiveType.Cube);
        go.name = name;
        go.transform.SetParent(parent.transform, false);
        go.transform.localPosition = pos;
        go.transform.localScale = scale;
        go.GetComponent<Renderer>().sharedMaterial = mat;
        if (!solid) UnityEngine.Object.DestroyImmediate(go.GetComponent<Collider>());
        return go;
    }

    static WheelCollider Wheel(GameObject car, string name, float x, float z, Material mat, out Transform mesh)
    {
        var go = new GameObject("WC_" + name);
        go.transform.SetParent(car.transform, false);
        go.transform.localPosition = new Vector3(x, 0f, z);
        var wc = go.AddComponent<WheelCollider>();
        wc.radius = 0.35f;
        wc.suspensionDistance = 0.2f;
        wc.suspensionSpring = new JointSpring { spring = 35000f, damper = 4500f, targetPosition = 0.5f };
        WheelFrictionCurve f = wc.forwardFriction; f.stiffness = 1.5f; wc.forwardFriction = f;
        WheelFrictionCurve s = wc.sidewaysFriction; s.stiffness = 1.5f; wc.sidewaysFriction = s;

        var holder = new GameObject("Wheel_" + name);
        holder.transform.SetParent(car.transform, false);
        holder.transform.localPosition = new Vector3(x, -0.1f, z);
        var cyl = GameObject.CreatePrimitive(PrimitiveType.Cylinder);
        cyl.transform.SetParent(holder.transform, false);
        cyl.transform.localRotation = Quaternion.Euler(0, 0, 90);
        cyl.transform.localScale = new Vector3(0.7f, 0.15f, 0.7f);
        cyl.GetComponent<Renderer>().sharedMaterial = mat;
        UnityEngine.Object.DestroyImmediate(cyl.GetComponent<Collider>());
        mesh = holder.transform;
        return wc;
    }
}
#endif
