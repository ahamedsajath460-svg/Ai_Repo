using UnityEngine;
using UnityEngine.EventSystems;

public enum CarButtonType { Left, Right, Gas, Reverse, Brake }

/// <summary>
/// Add this to a UI Button / Image. Works while the finger is held down.
/// </summary>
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
