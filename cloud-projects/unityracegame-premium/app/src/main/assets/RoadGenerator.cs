using System.Collections.Generic;
using UnityEngine;

/// <summary>
/// Endless / very long straight road made from repeating segments.
/// The segment prefab's pivot must be at its START (rear edge) and it should run along +Z.
/// Segments behind the car are recycled to the front, so the road never ends
/// and memory/performance stay low on phones.
/// </summary>
public class RoadGenerator : MonoBehaviour
{
    public Transform player;
    public GameObject roadSegmentPrefab;
    public float segmentLength = 50f;     // length of one road piece in metres (Z)
    public int segmentsAhead = 8;         // how many pieces to keep in front
    public int segmentsBehind = 2;        // how many to keep behind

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

        // when the car passes the 2nd segment, move the oldest to the front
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
