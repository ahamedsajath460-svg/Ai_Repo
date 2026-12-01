using UnityEngine;

/// <summary>
/// Forces the game to run in landscape on phones.
/// No need to add this to a scene - it runs automatically when the game starts.
/// </summary>
public static class LandscapeSetup
{
    [RuntimeInitializeOnLoadMethod(RuntimeInitializeLoadType.BeforeSceneLoad)]
    static void Init()
    {
        // Allow only landscape (both directions, so phone can flip 180 degrees)
        Screen.autorotateToPortrait = false;
        Screen.autorotateToPortraitUpsideDown = false;
        Screen.autorotateToLandscapeLeft = true;
        Screen.autorotateToLandscapeRight = true;
        Screen.orientation = ScreenOrientation.AutoRotation;

        // Screen off aagama, smooth 60 FPS
        Screen.sleepTimeout = SleepTimeout.NeverSleep;
        Application.targetFrameRate = 60;
    }
}
