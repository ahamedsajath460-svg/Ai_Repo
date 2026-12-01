#if UNITY_EDITOR
using UnityEditor;

/// <summary>
/// Automatically sets Player Settings > Resolution and Presentation > Orientation
/// to Auto Rotation with ONLY Landscape Left/Right allowed.
/// Runs once every time the editor loads/recompiles, so you don't have to set it by hand.
/// </summary>
[InitializeOnLoad]
public static class LandscapeBuildSettings
{
    static LandscapeBuildSettings()
    {
        PlayerSettings.defaultInterfaceOrientation = UIOrientation.AutoRotation;
        PlayerSettings.allowedAutorotateToPortrait = false;
        PlayerSettings.allowedAutorotateToPortraitUpsideDown = false;
        PlayerSettings.allowedAutorotateToLandscapeLeft = true;
        PlayerSettings.allowedAutorotateToLandscapeRight = true;
    }
}
#endif
