using UnityEngine;
using UnityEngine.EventSystems;

/// <summary>
/// Central mobile input. UI buttons (HoldButton) and optional tilt steering write here,
/// CarController reads from here.
/// Put one MobileInput on any GameObject in the scene (e.g. "GameManager").
/// </summary>
public class MobileInput : MonoBehaviour
{
    public static float Throttle;   // -1 (reverse) .. 1 (forward)
    public static float Steer;      // -1 (left) .. 1 (right)
    public static float Brake;      // 0 .. 1

    [Header("Tilt steering (phone gyro/accelerometer)")]
    public bool useTiltSteering = false;
    public float tiltSensitivity = 2.5f;

    // set by buttons
    public static float ButtonLeft, ButtonRight, ButtonGas, ButtonReverse, ButtonBrake;

    void Update()
    {
        float steer = ButtonRight - ButtonLeft;

        if (useTiltSteering)
        {
            // Input.acceleration is always in portrait device axes, so in landscape
            // the steering tilt is on the Y axis (sign flips with screen direction).
            float tilt = Screen.orientation == ScreenOrientation.LandscapeRight
                ? Input.acceleration.y
                : -Input.acceleration.y;
            steer = Mathf.Clamp(tilt * tiltSensitivity, -1f, 1f);
        }

        Steer = Mathf.Lerp(Steer, steer, 12f * Time.deltaTime);
        Throttle = ButtonGas - ButtonReverse;
        Brake = ButtonBrake;
    }
}

