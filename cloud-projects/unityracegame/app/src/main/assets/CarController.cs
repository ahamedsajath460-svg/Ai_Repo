using UnityEngine;

/// <summary>
/// Realistic-ish arcade car using WheelColliders (rear-wheel drive).
/// Attach to the car root (needs a Rigidbody, mass ~1500).
/// </summary>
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
    [Tooltip("Steering gets smaller at high speed so the car stays stable")]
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
        rb.centerOfMass = centerOfMass; // low CoM = car does not flip easily
    }

    void FixedUpdate()
    {
        float throttle = MobileInput.Throttle;
        float steerInput = MobileInput.Steer;
        float brake = MobileInput.Brake;

#if UNITY_EDITOR || UNITY_STANDALONE
        // Keyboard fallback for testing in the Editor
        if (Mathf.Abs(throttle) < 0.01f) throttle = Input.GetAxis("Vertical");
        if (Mathf.Abs(steerInput) < 0.01f) steerInput = Input.GetAxis("Horizontal");
        if (Input.GetKey(KeyCode.Space)) brake = 1f;
#endif

        float speed = SpeedKmh;

        // Motor
        float torque = (speed < maxSpeedKmh) ? throttle * motorTorque : 0f;
        rearLeftCollider.motorTorque = torque;
        rearRightCollider.motorTorque = torque;

        // Brake
        float b = brake * brakeTorque;
        frontLeftCollider.brakeTorque = b;
        frontRightCollider.brakeTorque = b;
        rearLeftCollider.brakeTorque = b;
        rearRightCollider.brakeTorque = b;

        // Speed-sensitive steering, smoothed
        float steerLimit = Mathf.Lerp(maxSteerAngle, maxSteerAngle * highSpeedSteerFactor,
                                      Mathf.Clamp01(speed / maxSpeedKmh));
        float targetSteer = steerInput * steerLimit;
        currentSteer = Mathf.Lerp(currentSteer, targetSteer, 8f * Time.fixedDeltaTime);
        frontLeftCollider.steerAngle = currentSteer;
        frontRightCollider.steerAngle = currentSteer;

        // Downforce for grip at speed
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
