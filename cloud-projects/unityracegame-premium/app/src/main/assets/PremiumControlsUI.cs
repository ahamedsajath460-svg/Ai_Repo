using UnityEngine;
using UnityEngine.UI;
using UnityEngine.EventSystems;

/// <summary>
/// Builds a premium-looking racing HUD at runtime (no scene setup needed):
///  - glass "keycap" Left / Right arrow buttons (bottom-left)
///  - Gas / Brake pedals + small Reverse button (bottom-right)
///  - circular speedometer (bottom-center)
/// All sprites are generated in code, so no art assets are required.
/// Buttons write into MobileInput through HoldButton, and also light up
/// when the keyboard arrows / WASD / Space are pressed (Editor / PC testing).
/// Any old HoldButton objects already in the scene are hidden.
/// </summary>
public class PremiumControlsUI : MonoBehaviour
{
    static readonly Color Cyan  = new Color(0.20f, 0.85f, 1.00f);
    static readonly Color Green = new Color(0.25f, 1.00f, 0.60f);
    static readonly Color Red   = new Color(1.00f, 0.28f, 0.36f);
    static readonly Color Amber = new Color(1.00f, 0.76f, 0.20f);

    [RuntimeInitializeOnLoadMethod(RuntimeInitializeLoadType.AfterSceneLoad)]
    static void AutoCreate()
    {
        if (FindFirstObjectByType<PremiumControlsUI>() != null) return;

        // hide old plain buttons if the scene already has some
        foreach (var old in FindObjectsByType<HoldButton>(FindObjectsSortMode.None))
            old.gameObject.SetActive(false);

        new GameObject("PremiumControls").AddComponent<PremiumControlsUI>();
    }

    Font font;

    void Awake()
    {
        font = GetFont();

        if (FindFirstObjectByType<EventSystem>() == null)
        {
            var es = new GameObject("EventSystem");
            es.AddComponent<EventSystem>();
            es.AddComponent<StandaloneInputModule>();
        }

        var canvasGO = new GameObject("PremiumCanvas");
        canvasGO.transform.SetParent(transform, false);
        var canvas = canvasGO.AddComponent<Canvas>();
        canvas.renderMode = RenderMode.ScreenSpaceOverlay;
        canvas.sortingOrder = 100;
        var scaler = canvasGO.AddComponent<CanvasScaler>();
        scaler.uiScaleMode = CanvasScaler.ScaleMode.ScaleWithScreenSize;
        scaler.referenceResolution = new Vector2(1920, 1080);
        scaler.matchWidthOrHeight = 0.5f;
        canvasGO.AddComponent<GraphicRaycaster>();
        var root = canvasGO.transform;

        // --- Steering keycaps (bottom-left)
        MakeKey(root, "Left",  CarButtonType.Left,  new Vector2(0, 0), new Vector2(90, 70),  new Vector2(230, 230), 56f,
                Cyan, Icon.Chevron, 0f,   false, new[] { KeyCode.LeftArrow, KeyCode.A });
        MakeKey(root, "Right", CarButtonType.Right, new Vector2(0, 0), new Vector2(350, 70), new Vector2(230, 230), 56f,
                Cyan, Icon.Chevron, 180f, false, new[] { KeyCode.RightArrow, KeyCode.D });

        // --- Pedals (bottom-right)
        MakeKey(root, "Gas",   CarButtonType.Gas,   new Vector2(1, 0), new Vector2(-90, 70),  new Vector2(200, 330), 52f,
                Green, Icon.Chevron, -90f, true, new[] { KeyCode.UpArrow, KeyCode.W }, "GAS");
        MakeKey(root, "Brake", CarButtonType.Brake, new Vector2(1, 0), new Vector2(-320, 70), new Vector2(200, 220), 52f,
                Red, Icon.Square, 0f, true, new[] { KeyCode.Space }, "BRAKE");
        MakeKey(root, "Reverse", CarButtonType.Reverse, new Vector2(1, 0), new Vector2(-320, 310), new Vector2(200, 90), 36f,
                Amber, Icon.Chevron, 90f, false, new[] { KeyCode.DownArrow, KeyCode.S }, "REV", 56);

        MakeSpeedometer(root);
    }

    // ------------------------------------------------------------------ buttons

    enum Icon { Chevron, Square }

    void MakeKey(Transform parent, string name, CarButtonType type, Vector2 anchor, Vector2 pos, Vector2 size,
                 float radius, Color accent, Icon icon, float iconRot, bool ridges, KeyCode[] keys,
                 string label = null, float iconSize = 110f)
    {
        // container (scaled on press)
        var container = NewRect(parent, name, anchor, anchor, pos, size);

        // glow behind
        float spread = 46f;
        var glow = NewRect(container, "Glow", new Vector2(.5f, .5f), new Vector2(.5f, .5f), Vector2.zero, size + Vector2.one * spread * 2f);
        var glowImg = glow.gameObject.AddComponent<Image>();
        glowImg.sprite = GlowSprite((int)size.x, (int)size.y, radius, spread);
        glowImg.color = new Color(accent.r, accent.g, accent.b, 0.28f);
        glowImg.raycastTarget = false;

        // body (touch target)
        var body = NewRect(container, "Body", new Vector2(.5f, .5f), new Vector2(.5f, .5f), Vector2.zero, size);
        var bodyImg = body.gameObject.AddComponent<Image>();
        bodyImg.sprite = BodySprite((int)size.x, (int)size.y, radius, accent, ridges);
        bodyImg.raycastTarget = true;

        // icon
        var iconRt = NewRect(body, "Icon", new Vector2(.5f, .5f), new Vector2(.5f, .5f),
                             label != null && type != CarButtonType.Reverse ? new Vector2(0, 40) : Vector2.zero,
                             Vector2.one * (icon == Icon.Square ? iconSize * 0.45f : iconSize));
        var iconImg = iconRt.gameObject.AddComponent<Image>();
        iconImg.sprite = icon == Icon.Chevron ? ChevronSprite(128) : SquareSprite(64);
        iconImg.color = accent;
        iconImg.raycastTarget = false;
        iconRt.localRotation = Quaternion.Euler(0, 0, iconRot);

        // label
        if (label != null)
        {
            bool small = type == CarButtonType.Reverse;
            var lbl = NewRect(body, "Label", new Vector2(.5f, small ? .5f : 0f), new Vector2(.5f, small ? .5f : 0f),
                              small ? new Vector2(34, 0) : new Vector2(0, 42), new Vector2(small ? 110 : size.x, 50));
            var t = lbl.gameObject.AddComponent<Text>();
            t.font = font; t.text = label; t.fontSize = small ? 30 : 36; t.fontStyle = FontStyle.Bold;
            t.alignment = TextAnchor.MiddleCenter; t.color = new Color(1, 1, 1, 0.9f);
            t.raycastTarget = false;
            lbl.gameObject.AddComponent<Shadow>().effectColor = new Color(0, 0, 0, 0.6f);
        }
        if (type == CarButtonType.Reverse) iconRt.anchoredPosition = new Vector2(-48, 0);

        var hb = body.gameObject.AddComponent<HoldButton>();
        hb.type = type;

        var fx = body.gameObject.AddComponent<PremiumButtonFx>();
        fx.container = container;
        fx.glow = glowImg;
        fx.body = bodyImg;
        fx.icon = iconImg;
        fx.accent = accent;
        fx.keys = keys;
    }

    // ------------------------------------------------------------------ speedometer

    void MakeSpeedometer(Transform parent)
    {
        var rt = NewRect(parent, "Speedometer", new Vector2(.5f, 0), new Vector2(.5f, 0), new Vector2(0, 40), new Vector2(320, 320));

        var disc = NewRect(rt, "Disc", new Vector2(.5f, .5f), new Vector2(.5f, .5f), Vector2.zero, new Vector2(300, 300));
        var discImg = disc.gameObject.AddComponent<Image>();
        discImg.sprite = BodySprite(300, 300, 150, Cyan, false);
        discImg.color = new Color(1, 1, 1, 0.85f);
        discImg.raycastTarget = false;

        var arcSprite = ArcSprite(300, 22f, 270f);

        var track = NewRect(rt, "Track", new Vector2(.5f, .5f), new Vector2(.5f, .5f), Vector2.zero, new Vector2(300, 300));
        var trackImg = track.gameObject.AddComponent<Image>();
        trackImg.sprite = arcSprite; trackImg.color = new Color(1, 1, 1, 0.10f); trackImg.raycastTarget = false;
        track.localRotation = Quaternion.Euler(0, 0, -45f);

        var fill = NewRect(rt, "Fill", new Vector2(.5f, .5f), new Vector2(.5f, .5f), Vector2.zero, new Vector2(300, 300));
        var fillImg = fill.gameObject.AddComponent<Image>();
        fillImg.sprite = arcSprite; fillImg.color = Cyan; fillImg.raycastTarget = false;
        fillImg.type = Image.Type.Filled;
        fillImg.fillMethod = Image.FillMethod.Radial360;
        fillImg.fillOrigin = (int)Image.Origin360.Bottom;
        fillImg.fillClockwise = true;
        fillImg.fillAmount = 0f;
        fill.localRotation = Quaternion.Euler(0, 0, -45f);

        var num = NewRect(rt, "Speed", new Vector2(.5f, .5f), new Vector2(.5f, .5f), new Vector2(0, 14), new Vector2(240, 110));
        var numT = num.gameObject.AddComponent<Text>();
        numT.font = font; numT.fontSize = 96; numT.fontStyle = FontStyle.Bold; numT.text = "0";
        numT.alignment = TextAnchor.MiddleCenter; numT.color = Color.white; numT.raycastTarget = false;
        numT.horizontalOverflow = HorizontalWrapMode.Overflow;
        num.gameObject.AddComponent<Shadow>().effectColor = new Color(0, 0, 0, 0.6f);

        var unit = NewRect(rt, "Unit", new Vector2(.5f, .5f), new Vector2(.5f, .5f), new Vector2(0, -52), new Vector2(200, 40));
        var unitT = unit.gameObject.AddComponent<Text>();
        unitT.font = font; unitT.fontSize = 30; unitT.fontStyle = FontStyle.Bold; unitT.text = "KM/H";
        unitT.alignment = TextAnchor.MiddleCenter; unitT.color = new Color(1, 1, 1, 0.55f); unitT.raycastTarget = false;

        var sp = rt.gameObject.AddComponent<PremiumSpeedometer>();
        sp.speedText = numT;
        sp.fill = fillImg;
    }

    // ------------------------------------------------------------------ helpers

    static RectTransform NewRect(Transform parent, string name, Vector2 anchor, Vector2 pivot, Vector2 pos, Vector2 size)
    {
        var go = new GameObject(name, typeof(RectTransform));
        var rt = (RectTransform)go.transform;
        rt.SetParent(parent, false);
        rt.anchorMin = rt.anchorMax = anchor;
        rt.pivot = pivot;
        rt.anchoredPosition = pos;
        rt.sizeDelta = size;
        return rt;
    }

    static Font GetFont()
    {
        Font f = null;
#if UNITY_6000_0_OR_NEWER
        f = Resources.GetBuiltinResource<Font>("LegacyRuntime.ttf");
#else
        f = Resources.GetBuiltinResource<Font>("Arial.ttf");
#endif
        if (f == null) f = Font.CreateDynamicFontFromOSFont("Arial", 32);
        return f;
    }

    // ------------------------------------------------------------------ procedural sprites

    static float RBox(float px, float py, float hw, float hh, float r)
    {
        float qx = Mathf.Abs(px) - (hw - r);
        float qy = Mathf.Abs(py) - (hh - r);
        float ox = Mathf.Max(qx, 0f), oy = Mathf.Max(qy, 0f);
        return Mathf.Sqrt(ox * ox + oy * oy) + Mathf.Min(Mathf.Max(qx, qy), 0f) - r;
    }

    static Sprite MakeSprite(Texture2D tex)
    {
        tex.wrapMode = TextureWrapMode.Clamp;
        tex.filterMode = FilterMode.Bilinear;
        tex.Apply();
        return Sprite.Create(tex, new Rect(0, 0, tex.width, tex.height), new Vector2(.5f, .5f), 100f);
    }

    /// Dark glass body, accent border, top gloss, soft accent glow at the bottom, optional pedal ridges.
    static Sprite BodySprite(int w, int h, float r, Color accent, bool ridges)
    {
        r = Mathf.Min(r, Mathf.Min(w, h) * 0.5f);
        var tex = new Texture2D(w, h, TextureFormat.RGBA32, false);
        var px = new Color[w * h];
        Color top = new Color(0.17f, 0.19f, 0.26f, 0.94f);
        Color bot = new Color(0.04f, 0.05f, 0.08f, 0.94f);
        float bw = 4f;
        for (int y = 0; y < h; y++)
        {
            float gy = y / (float)(h - 1);
            for (int x = 0; x < w; x++)
            {
                float cx = x + 0.5f - w * 0.5f, cy = y + 0.5f - h * 0.5f;
                float d = RBox(cx, cy, w * 0.5f, h * 0.5f, r);
                float cov = Mathf.Clamp01(0.5f - d);
                if (cov <= 0f) { px[y * w + x] = Color.clear; continue; }

                Color c = Color.Lerp(bot, top, gy);
                // accent glow rising from the bottom
                c = Color.Lerp(c, new Color(accent.r, accent.g, accent.b, c.a), Mathf.Pow(1f - gy, 3f) * 0.25f);
                // top gloss
                float gloss = 0.14f * Mathf.Clamp01((gy - 0.5f) / 0.5f);
                c = Color.Lerp(c, new Color(1, 1, 1, c.a), gloss);

                if (ridges && gy > 0.10f && gy < 0.90f && Mathf.Abs(cx) < w * 0.5f - 26f && (y % 22) < 5)
                    c = Color.Lerp(c, new Color(0, 0, 0, c.a), 0.35f);

                // accent border (brighter on top)
                float m = Mathf.Clamp01(d + bw + 0.5f);
                Color bc = Color.Lerp(new Color(accent.r, accent.g, accent.b, 0.45f), new Color(accent.r, accent.g, accent.b, 1f), gy);
                c = Color.Lerp(c, bc, m);

                c.a *= cov;
                px[y * w + x] = c;
            }
        }
        tex.SetPixels(px);
        return MakeSprite(tex);
    }

    /// Soft outer glow that extends `spread` pixels beyond the rounded rect.
    static Sprite GlowSprite(int w, int h, float r, float spread)
    {
        int W = w + (int)spread * 2, H = h + (int)spread * 2;
        var tex = new Texture2D(W, H, TextureFormat.RGBA32, false);
        var px = new Color[W * H];
        for (int y = 0; y < H; y++)
            for (int x = 0; x < W; x++)
            {
                float d = RBox(x + 0.5f - W * 0.5f, y + 0.5f - H * 0.5f, w * 0.5f, h * 0.5f, r);
                float a = d <= 0f ? 1f : Mathf.Clamp01(1f - d / spread);
                a = a * a;
                px[y * W + x] = new Color(1, 1, 1, a);
            }
        tex.SetPixels(px);
        return MakeSprite(tex);
    }

    /// White rounded chevron "<" (pointing left); rotate/tint on the Image.
    static Sprite ChevronSprite(int s)
    {
        var tex = new Texture2D(s, s, TextureFormat.RGBA32, false);
        var px = new Color[s * s];
        Vector2 a = new Vector2(0.64f, 0.18f), b = new Vector2(0.34f, 0.50f), c = new Vector2(0.64f, 0.82f);
        float thick = 0.085f;
        for (int y = 0; y < s; y++)
            for (int x = 0; x < s; x++)
            {
                Vector2 p = new Vector2((x + 0.5f) / s, (y + 0.5f) / s);
                float d = Mathf.Min(SegDist(p, a, b), SegDist(p, b, c));
                float cov = Mathf.Clamp01((thick - d) * s + 0.5f);
                px[y * s + x] = new Color(1, 1, 1, cov);
            }
        tex.SetPixels(px);
        return MakeSprite(tex);
    }

    static float SegDist(Vector2 p, Vector2 a, Vector2 b)
    {
        Vector2 pa = p - a, ba = b - a;
        float h = Mathf.Clamp01(Vector2.Dot(pa, ba) / Vector2.Dot(ba, ba));
        return (pa - ba * h).magnitude;
    }

    static Sprite SquareSprite(int s)
    {
        var tex = new Texture2D(s, s, TextureFormat.RGBA32, false);
        var px = new Color[s * s];
        for (int y = 0; y < s; y++)
            for (int x = 0; x < s; x++)
            {
                float d = RBox(x + 0.5f - s * 0.5f, y + 0.5f - s * 0.5f, s * 0.5f, s * 0.5f, s * 0.2f);
                px[y * s + x] = new Color(1, 1, 1, Mathf.Clamp01(0.5f - d));
            }
        tex.SetPixels(px);
        return MakeSprite(tex);
    }

    /// Ring arc; angle measured clockwise from the bottom, from 0 to arcDeg.
    static Sprite ArcSprite(int s, float thickness, float arcDeg)
    {
        var tex = new Texture2D(s, s, TextureFormat.RGBA32, false);
        var px = new Color[s * s];
        float R = s * 0.5f - 4f;
        for (int y = 0; y < s; y++)
            for (int x = 0; x < s; x++)
            {
                float dx = x + 0.5f - s * 0.5f, dy = y + 0.5f - s * 0.5f;
                float len = Mathf.Sqrt(dx * dx + dy * dy);
                float dist = Mathf.Abs(len - (R - thickness * 0.5f)) - thickness * 0.5f;
                float cov = Mathf.Clamp01(0.5f - dist);
                float ang = Mathf.Atan2(-dx, -dy) * Mathf.Rad2Deg;
                if (ang < 0f) ang += 360f;
                if (ang > arcDeg) cov = 0f;
                px[y * s + x] = new Color(1, 1, 1, cov);
            }
        tex.SetPixels(px);
        return MakeSprite(tex);
    }
}

/// <summary>Press animation + glow; also reacts to keyboard keys.</summary>
public class PremiumButtonFx : MonoBehaviour, IPointerDownHandler, IPointerUpHandler, IPointerExitHandler
{
    public RectTransform container;
    public Image glow, body, icon;
    public Color accent = Color.cyan;
    public KeyCode[] keys;

    bool pointerDown;
    float t;

    public void OnPointerDown(PointerEventData e) => pointerDown = true;
    public void OnPointerUp(PointerEventData e) => pointerDown = false;
    public void OnPointerExit(PointerEventData e) => pointerDown = false;
    void OnDisable() { pointerDown = false; t = 0f; }

    void Update()
    {
        bool held = pointerDown;
        if (!held && keys != null)
            foreach (var k in keys) if (Input.GetKey(k)) { held = true; break; }

        t = Mathf.MoveTowards(t, held ? 1f : 0f, Time.unscaledDeltaTime * 14f);

        container.localScale = Vector3.one * Mathf.Lerp(1f, 0.93f, t);
        glow.color = new Color(accent.r, accent.g, accent.b, Mathf.Lerp(0.28f, 0.95f, t));
        body.color = Color.Lerp(Color.white, Color.Lerp(Color.white, accent, 0.45f), t);
        icon.color = Color.Lerp(accent, Color.white, t * 0.6f);
    }
}

/// <summary>Circular speedometer fed by CarController.SpeedKmh.</summary>
public class PremiumSpeedometer : MonoBehaviour
{
    public Text speedText;
    public Image fill;

    CarController car;
    float shown;

    void Update()
    {
        if (car == null)
        {
            car = FindFirstObjectByType<CarController>();
            if (car == null) return;
        }

        shown = Mathf.Lerp(shown, car.SpeedKmh, 10f * Time.unscaledDeltaTime);
        float ratio = Mathf.Clamp01(shown / Mathf.Max(1f, car.maxSpeedKmh));

        speedText.text = Mathf.RoundToInt(shown).ToString();
        fill.fillAmount = 0.75f * ratio;   // gauge arc is 270 degrees = 0.75 of a full circle

        // cyan -> amber -> red as speed rises
        fill.color = ratio < 0.6f
            ? Color.Lerp(new Color(0.20f, 0.85f, 1f), new Color(1f, 0.76f, 0.20f), ratio / 0.6f)
            : Color.Lerp(new Color(1f, 0.76f, 0.20f), new Color(1f, 0.28f, 0.36f), (ratio - 0.6f) / 0.4f);
    }
}
