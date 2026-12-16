const M = Modifier, P = ColorProvider, { Normal, SemiBold, Bold } = FontWeight, DAY = 86400000;
const K = { ground: P("#14171C", "#0E1014"), ink: P("#FFFFFF", "#F2F3F5"), soft: P("#B8BEC8", "#AEB4BE"), work: P("#F5B544", "#E9A93A"), home: P("#6FC3A8", "#62B79C"), onTag: P("#14171C", "#14171C"), softOnTag: P("#3A3020", "#2E2615"), softOnHome: P("#1E3A31", "#183128") };
const HOSTS = ["calendar.google.com", "mail.google.com", "www.google.com"];
// SYSTEM
const edge = ctx => (ctx.width < 150 || ctx.height < 130 ? 16 : 20);
const say = (text, size, weight, color, m = M, more) => Text(String(text), m, { fontSize: size, fontWeight: weight, color, letterSpacing: 0, maxLines: 1, overflow: TextOverflow.Ellipsis, ...(more?.maxLines > 1 && size < 20 ? { lineHeight: size * 1.3 } : {}), ...more });
const fits = (room, pitch, ctx) => Math.max(1, Math.floor(room / (pitch * Math.min(ctx.fontScale, 1.2)) + (ctx.fontScale > 1 ? 0.15 : 0)));
const text = v => (typeof v === "string" ? v.trim() : "");
const okUrl = v => (typeof v === "string" && HOSTS.some(h => v.startsWith("https://" + h + "/")) ? v : null);
const pick = o => ({ text: o && typeof o === "object" ? text(o.text) : "", url: o && typeof o === "object" ? okUrl(o.url) : null });

const AREAS = [
  { key: "field", tag: "שטח ומכירות", short: "שטח", work: true, none: "אין פגישות היום" },
  { key: "mails", tag: "לקוחות וספקים פתוח", short: "לקוחות", work: true, none: "אין מיילים פתוחים" },
  { key: "personal", tag: "אישי ומשפחה", short: "אישי", work: false, none: "אין תזכורת להיום" },
  { key: "home", tag: "בית ובניין", short: "בית", work: false, none: "אין פריט פתוח" },
];

widget = {
  initialState: { at: 0, field: { text: "", url: null }, mails: { text: "", url: null }, personal: { text: "", url: null }, home: { text: "", url: null }, count: 0 },
  refreshMinutes: 60,
  async load(ctx) {
    const d = storage.get("data", null), at = d && typeof d.at === "string" ? Date.parse(d.at) : NaN;
    ctx.state.at = isNaN(at) ? 0 : at;
    for (const a of AREAS) ctx.state[a.key] = pick(d ? d[a.key] : null);
    ctx.state.count = d && typeof d.count === "number" && d.count > 0 ? Math.min(Math.round(d.count), 3) : 0;
  },
  actions: {
    async refresh(ctx) { await widget.load(ctx); },
  },
  render(ctx) {
    const W = ctx.width, H = ctx.height, f = ctx.size, s = ctx.state, E = edge(ctx), fs = Math.min(ctx.fontScale, 1.3);
    const small = f === "small", wide = f === "wide", side = wide && H < 300 && (W >= 330 || H < 160);
    const age = Math.floor((ctx.now - s.at) / DAY), old = s.at > 0 && age >= 2, ageText = "לפני " + age + " ימים";
    const refresh = IconButton({ onClick: action("refresh") }, Icon("arrowClockwise", M.size(20), { tint: K.ink, contentDescription: "רענון" }));
    const body = a => {
      const v = s[a.key];
      if (!s.at) return a.key === "field" ? "הבריף מגיע בבוקר" : "ממתין לבריף";
      const t = v.text || a.none;
      return a.key === "mails" && s.count > 0 && v.text ? s.count + " · " + t : t;
    };
    // Each row is a box in the color of its area: amber for work, mint for home.
    const z = W < 150 || small || side && H < 220 ? 13 : 15;
    const lines = W < 150 ? 4 : side ? (H < 160 || W < 330 ? 3 : 2) : small || W >= 250 ? 2 : 3;
    const pitch = side ? 10 + lines * z * 1.3 : 14 + 17 + 4 + lines * z * 1.3;
    const room = side ? H - 16 : small ? H - 22 - (old ? 20 : 0) : H - 56 - 8;
    const k = Math.min(4, fits(room, pitch, ctx));
    const row = a => {
      const fill = a.work ? K.work : K.home, quiet = a.work ? K.softOnTag : K.softOnHome, words = say(body(a), z, Normal, K.onTag, side ? M.weight(1) : M, { maxLines: lines });
      return Box(M.fillMaxWidth().fillParentMaxHeight(1 / k).padding({ vertical: 3 }),
        side
          ? Row(M.fillMaxSize().clip(RoundedCornerShape(12)).background(fill).clickable(openUrl(s[a.key].url)).padding({ horizontal: 10 }), { verticalAlignment: Alignment.CenterVertically, horizontalArrangement: Arrangement.spacedBy(8) },
            say(a.short, 13, Bold, quiet, M.width(46)), words)
          : Column(M.fillMaxSize().clip(RoundedCornerShape(12)).background(fill).clickable(openUrl(s[a.key].url)).padding({ horizontal: 10, vertical: 4 }), { verticalArrangement: Arrangement.Center },
            say(W * fs < 200 ? a.short : a.tag, 13, Bold, quiet), Spacer(M.height(4)), words));
    };
    const list = m => LazyColumn(m, items(AREAS, { key: a => a.key }, row));
    let root;
    if (side) {
      root = Row(M.fillMaxSize(),
        list(M.weight(1).fillMaxHeight().padding({ start: 12, top: 5, bottom: 5 })),
        Column(M.width(60).fillMaxHeight().padding({ top: 8, bottom: 8 }), { horizontalAlignment: Alignment.CenterHorizontally },
          refresh, old ? say(ageText, 13, Normal, K.soft, M.padding({ horizontal: 4 }), { maxLines: 3, textAlign: TextAlign.Center }) : null));
    } else if (small) {
      root = Column(M.fillMaxSize().padding({ horizontal: 8, vertical: 5 }),
        Row(M.fillMaxWidth().padding({ horizontal: 8, top: 3, bottom: 3 }), { horizontalArrangement: Arrangement.spacedBy(4) },
          AREAS.map(a => Box(M.weight(1).height(6).background(a.work ? K.work : K.home, CircleShape)))),
        old ? say(ageText, 13, Normal, K.soft, M.padding({ horizontal: 8, bottom: 2 })) : null,
        list(M.weight(1).fillMaxWidth()));
    } else {
      const head = Row(M.fillMaxWidth().padding({ start: E, end: 8, top: 4 }), { verticalAlignment: Alignment.CenterVertically },
        W * fs >= 200 ? say("בריף בוקר", 17, Bold, K.ink, M.weight(1)) : Spacer(M.weight(1)),
        old ? say(ageText, 13, Normal, K.soft, M.padding({ end: 4 })) : null, refresh);
      root = Column(M.fillMaxSize(), head, list(M.weight(1).fillMaxWidth().padding({ horizontal: 12, bottom: 5 })));
    }
    return CompositionLocalProvider(LocalLayoutDirection.provides(LayoutDirection.Rtl), Surface({ color: K.ground, contentColor: K.ink }, root));
  },
  leftOut: { small: ["refresh"] },
};
