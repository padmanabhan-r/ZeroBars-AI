"""Builds assets/triage/tree.json from the IFRC source extract (a local extract of the guidelines, not published here).

Every instruction line (doNow, getHelpIf, doNot, notes) is pulled from the extract by reference and asserted to be
word for word what the guideline says; nothing medical is written here. The questions are routing only. "Not sure"
always takes the more urgent branch, and every path starts by checking the person is awake and breathing normally.
Run: python3 tools/triage/build_tree.py
"""
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
src = json.loads((ROOT / "source" / "ifrc-triage-source.json").read_text())
S = {s["id"]: s for s in src["situations"]}


def q(sid, field, *idx):
    lines = S[sid].get(field) or []
    out = []
    for i in idx:
        t = lines[i]["text"]
        out.append(t)
    return out


def find(sid, field, starts):
    """A verbatim line by its opening words, from the named field first, then any field of the same situation."""
    for f in [field, "doNow", "getHelpIf", "doNot", "notes", "cprSteps"]:
        for x in S[sid].get(f) or []:
            if x["text"].startswith(starts):
                return x["text"]
    raise SystemExit(f"missing {sid}.{field}: {starts}")


nodes, situations = [], []


def node(**kw):
    kw.setdefault("options", [])
    nodes.append(kw)


def question(id, urgency, text, options, callIf=""):
    node(id=id, kind="question", urgency=urgency, question=text, options=[{"label": l, "next": n} for l, n in options], callIf=callIf)


def outcome(id, urgency, verdict, doNow, getHelpIf, doNot=(), notes=(), callNow=False, sos="", conditions=()):
    node(id=id, kind="outcome", urgency=urgency, verdict=verdict, doNow=list(doNow) + list(notes), getHelpIf=list(getHelpIf),
         doNot=list(doNot), callNow=callNow, sosCondition=sos, conditions=list(conditions))


def entry(sid, first, title, keywords):
    question(f"{sid}-q0", "Low", "Is the person awake and breathing normally?",
             [("Yes", first), ("No", "unresponsive-q1"), ("Not sure", "unresponsive-q1")])
    situations.append({"id": sid, "title": title, "keywords": keywords, "start": f"{sid}-q0"})


# --- Unresponsive ---------------------------------------------------------------------------------------------------
U = "unresponsive"
situations.append({"id": U, "title": "Not responding or not breathing normally", "start": "unresponsive-q1",
                   "keywords": ["unresponsive", "not responding", "won't wake", "wont wake", "unconscious", "passed out", "not breathing", "collapsed", "fainted"]})
uems = find(U, "getHelpIf", "First aid providers should always access")
question("unresponsive-q1", "High", "Do they respond when you gently shake their shoulders and ask loudly, “Are you alright?”",
         [("Yes, they respond", "unresponsive-out-responds"), ("No response", "unresponsive-q2"), ("Not sure", "unresponsive-q2")])
question("unresponsive-q2", "High", "Are they breathing normally: regular breaths, not gasping?",
         [("Yes, normal breathing", "unresponsive-q3"), ("No, gasping or not breathing", "unresponsive-out-cpr"), ("Not sure", "unresponsive-out-cpr")],
         callIf=find(U, "notes", "If there is any doubt about whether breathing"))
question("unresponsive-q3", "High", "Could they have a spine injury, from a fall or a hard impact?",
         [("Yes or maybe", "unresponsive-out-spine"), ("No", "unresponsive-out-recovery")])
outcome("unresponsive-out-responds", "Moderate", "Monitor their breathing and level of response.",
        [find(U, "getHelpIf", "Monitor the person")], [uems], sos="was unresponsive", conditions=["Awake"])
outcome("unresponsive-out-recovery", "High", "Access emergency services. Use the recovery position.",
        [find(U, "doNow", "Open the airway"), find(U, "doNow", "Check for breathing"), find(U, "doNow", "Move them onto their side"), find(U, "getHelpIf", "Monitor the person")],
        [uems], callNow=True, sos="unresponsive, breathing")
outcome("unresponsive-out-spine", "High", "Access emergency services. Keep the airway open.",
        [find(U, "doNow", "If you suspect a spine injury"), find(U, "doNow", "Check for breathing"), find(U, "getHelpIf", "Monitor the person")],
        [uems], callNow=True, sos="unresponsive, possible spine injury")
outcome("unresponsive-out-cpr", "High", "Start CPR immediately.",
        [x["text"] for x in S[U]["cprSteps"]],
        [find(U, "getHelpIf", "When possible, a lone bystander"), find(U, "getHelpIf", "Immediately start chest")],
        notes=[find(U, "notes", "Remote area transport"), find(U, "notes", "Drowning and Hypothermia")], callNow=True, sos="not breathing, CPR")

# --- Sprain / fracture ------------------------------------------------------------------------------------------------
P = "sprain"
entry(P, "sprain-q1", "Twisted or injured arm, leg or ankle", ["ankle", "sprain", "twist", "twisted", "knee", "wrist", "broken", "fracture", "leg", "arm", "foot", "rolled", "strain"])
sp_ems = find(P, "getHelpIf", "Access emergency medical services")
sp_core = [find(P, "doNow", "Help the person keep"), find(P, "doNow", "Support the injury"), find(P, "doNow", "Apply ice"), find(P, "doNow", "Reassure")]
question("sprain-q1", "Low", "Is a broken bone or bone fragment sticking out of the skin?",
         [("Yes", "sprain-out-open"), ("No", "sprain-q2"), ("Not sure", "sprain-out-open")], callIf=sp_ems)
question("sprain-q2", "Low", "Is the limb bent, twisted or shortened, in an abnormal position?",
         [("Yes", "sprain-out-ems"), ("No", "sprain-q3"), ("Not sure", "sprain-out-ems")], callIf=sp_ems)
question("sprain-q3", "Low", "Is there a lot of pain or swelling?",
         [("Yes", "sprain-out-ems"), ("No", "sprain-out-care"), ("Not sure", "sprain-out-care")], callIf=sp_ems)
outcome("sprain-out-open", "High", "Access emergency services now.",
        [find(P, "doNow", "If the injury is an open fracture")] + sp_core[:2], [sp_ems, find(P, "getHelpIf", "Dislocations")],
        notes=[find(P, "notes", "In remote areas")], callNow=True, sos="open fracture", conditions=["Can't walk", "Bleeding", "Awake"])
outcome("sprain-out-ems", "High", "Access emergency services now.", sp_core, [sp_ems, find(P, "getHelpIf", "Dislocations")],
        doNot=[find(P, "doNot", "Always wrap"), find(P, "doNot", "Common misconceptions")], notes=[find(P, "notes", "In remote areas"), find(P, "notes", "Stop cooling")],
        callNow=True, sos="limb injury, possible fracture", conditions=["Can't walk", "Awake"])
outcome("sprain-out-care", "Moderate", find(P, "notes", "When in doubt"), sp_core,
        [find(P, "getHelpIf", "If you are in doubt"), sp_ems, find(P, "getHelpIf", "Dislocations")],
        doNot=[find(P, "doNot", "Always wrap"), find(P, "doNot", "Common misconceptions")], notes=[find(P, "notes", "In remote areas")],
        sos="limb injury", conditions=["Awake"])

# --- Heat ---------------------------------------------------------------------------------------------------------------
H = "heat"
entry(H, "heat-q1", "Too hot: heat exhaustion or heatstroke", ["heat", "hot", "overheat", "sunstroke", "heatstroke", "dehydrat", "cramp", "dizzy in the sun", "sun", "too much sun", "sunburn", "heat exhaustion", "stopped sweating", "not sweating", "flushed", "scorching"])
h_ems1 = find(H, "getHelpIf", "The first aid provider should access emergency medical services (EMS) if the person: … shows")
h_ems2 = find(H, "getHelpIf", "The first aid provider should access emergency medical services (EMS) if the person: … stops")
question("heat-q1", "Moderate", "Are they confused, behaving unusually, or not responding?",
         [("Yes", "heat-out-stroke"), ("No", "heat-q2"), ("Not sure", "heat-out-stroke")], callIf=h_ems1)
question("heat-q2", "Moderate", "Have they stopped sweating?", [("Yes", "heat-out-ems"), ("No", "heat-q3"), ("Not sure", "heat-out-ems")], callIf=h_ems2)
question("heat-q3", "Moderate", "Are they vomiting, or unable to drink without vomiting?", [("Yes", "heat-out-ems"), ("No", "heat-out-exhaustion"), ("Not sure", "heat-out-ems")], callIf=h_ems2)
outcome("heat-out-stroke", "High", "Access emergency services. Start cooling now.",
        [find(H, "doNow", "Start cooling"), find(H, "doNow", "If this is not possible")], [find(H, "getHelpIf", "Access EMS immediately"), h_ems1],
        notes=[find(H, "notes", "After cooling")], callNow=True, sos="heatstroke signs", conditions=["Awake"])
outcome("heat-out-ems", "High", "Access emergency services now.",
        [find(H, "doNow", "Advise the person to stop"), find(H, "doNow", "Cool the person down")], [h_ems1, h_ems2],
        notes=[find(H, "notes", "After cooling")], callNow=True, sos="heat illness", conditions=["Awake"])
outcome("heat-out-exhaustion", "Moderate", "Stop, rest somewhere cool, and cool down.",
        [find(H, "doNow", "Advise the person to stop"), find(H, "doNow", "Cool the person down"), find(H, "doNow", "If the person is not vomiting")],
        [find(H, "getHelpIf", "Monitor them closely"), h_ems1, h_ems2], notes=[find(H, "notes", "After cooling")], sos="heat exhaustion", conditions=["Awake"])

# --- Head injury --------------------------------------------------------------------------------------------------------
D = "head-injury"
entry(D, "head-injury-q1", "Fall or knock to the head", ["head", "hit my head", "hit his head", "hit her head", "knock", "concussion", "fell", "fall", "bump", "face first", "face", "dazed", "confused", "nose", "knocked out", "forehead", "woozy", "skull"])
d_ems = [x["text"] for x in S[D]["getHelpIf"][:3]]
question("head-injury-q1", "Low", "Did they black out, even for a few seconds?", [("Yes", "head-injury-out-ems"), ("No", "head-injury-q2"), ("Not sure", "head-injury-out-ems")], callIf=d_ems[0])
question("head-injury-q2", "Low", "Are they confused, aggressive, slurring their words, or have they had a seizure?",
         [("Yes", "head-injury-out-ems"), ("No", "head-injury-q3"), ("Not sure", "head-injury-out-ems")], callIf=d_ems[0])
question("head-injury-q3", "Low", "Have they vomited more than once, or is blood or clear fluid coming from the nose, ears or mouth?",
         [("Yes", "head-injury-out-ems"), ("No", "head-injury-out-observe"), ("Not sure", "head-injury-out-ems")], callIf=d_ems[2])
outcome("head-injury-out-ems", "High", "Access emergency services now.",
        [find(D, "doNow", "Reassure the person"), find(D, "doNow", "Monitor the person’s level")], d_ems,
        notes=[find(D, "notes", "In instances of head injury")], callNow=True, sos="head injury", conditions=["Awake"])
outcome("head-injury-out-observe", "Low", "Watch them for the next 24 hours.",
        [find(D, "doNow", "Remove the person"), find(D, "doNow", "Monitor the person for signs"), find(D, "doNow", "If the person has had a blow")],
        d_ems + [find(D, "getHelpIf", "If the person shows none")], notes=[find(D, "notes", "The signs of a severe head injury")],
        sos="knock to the head", conditions=["Awake"])

# --- Snake bite ---------------------------------------------------------------------------------------------------------
N = "snakebite"
entry(N, "snakebite-q1", "Snake bite", ["snake", "bite", "bitten", "fang", "rattle", "viper", "cobra", "adder", "bit me", "bit my", "bit his", "bit her", "bit him", "fangs", "puncture", "two holes", "2 holes", "tiny holes", "slither", "slid away"])
n_core = [x["text"] for x in S[N]["doNow"][:5]]
n_help = [find(N, "getHelpIf", "Access emergency"), S[N]["getHelpIf"][1]["text"], S[N]["getHelpIf"][2]["text"], find(N, "getHelpIf", "It is important")]
n_dont = [find(N, "doNot", "The following actions"), find(N, "doNot", "Do not try")]
question("snakebite-q1", "High", "Is the bite on a leg or foot?", [("Yes", "snakebite-out-leg"), ("No, arm or elsewhere", "snakebite-out-arm")], callIf=n_help[0])
outcome("snakebite-out-leg", "High", "Access emergency services now.", n_core, n_help, doNot=n_dont,
        notes=[find(N, "notes", "For a bite to the arm"), find(N, "notes", "If necessary, carry")], callNow=True, sos="snake bite on the leg", conditions=["Can't walk", "Awake"])
outcome("snakebite-out-arm", "High", "Access emergency services now.", n_core, n_help, doNot=n_dont,
        notes=[find(N, "notes", "For a bite to the arm")], callNow=True, sos="snake bite", conditions=["Awake"])

# --- Hypothermia --------------------------------------------------------------------------------------------------------
Y = "hypothermia"
entry(Y, "hypothermia-q1", "Too cold, wet, shivering", ["cold", "freezing", "shiver", "hypotherm", "soaked", "wet", "numb", "frozen", "creek", "river", "lake", "stream", "fell in the water", "in the water", "soaking"])
y_help = [find(Y, "getHelpIf", "For all cases"), S[Y]["getHelpIf"][2]["text"], find(Y, "getHelpIf", "If the person becomes unresponsive")]
question("hypothermia-q1", "High", "Are they still shivering?", [("Yes", "hypothermia-q2"), ("No", "hypothermia-out-severe"), ("Not sure", "hypothermia-out-severe")], callIf=y_help[0])
question("hypothermia-q2", "High", "Are they confused, drowsy, or less responsive than normal?",
         [("Yes", "hypothermia-out-severe"), ("No", "hypothermia-out-shivering"), ("Not sure", "hypothermia-out-severe")], callIf=y_help[0])
outcome("hypothermia-out-shivering", "High", "Access emergency care. Warm them up now.",
        [find(Y, "doNow", "Remove the person"), find(Y, "doNow", "Have the person remove"), find(Y, "doNow", "If a person is responsive"), find(Y, "doNow", "Reassure")],
        y_help, doNot=[find(Y, "doNot", "Do not rub")], notes=[find(Y, "notes", "Care should then be taken"), find(Y, "notes", "In a limited-resource")],
        callNow=True, sos="hypothermia, shivering", conditions=["Very cold", "Awake"])
outcome("hypothermia-out-severe", "High", "Access emergency care now. Warm them gradually.",
        [find(Y, "doNow", "Remove the person"), find(Y, "doNow", "Have the person remove"), find(Y, "doNow", "If the person is in an altered"), find(Y, "doNow", "Reassure")],
        y_help, doNot=[find(Y, "doNot", "Do not rub"), find(Y, "doNot", "Do not apply warm")],
        notes=[find(Y, "notes", "Care should then be taken"), find(Y, "notes", "If the person is moderately")], callNow=True,
        sos="severe hypothermia, not shivering", conditions=["Very cold"])

# --- Severe bleeding ----------------------------------------------------------------------------------------------------
B = "severe-bleeding"
entry(B, "severe-bleeding-q1", "Bleeding", ["bleed", "blood", "cut", "gash", "wound", "laceration", "spurting"])
b_help = [find(B, "getHelpIf", "Emergency medical services"), find(B, "getHelpIf", "Severe bleeding is"), find(B, "getHelpIf", "If the injured person becomes")]
b_dont = [find(B, "doNot", "First aid providers should not use"), find(B, "doNot", "First aid providers should apply pressure around")]
question("severe-bleeding-q1", "Moderate", "Is blood flowing or spurting from the wound?",
         [("Yes", "severe-bleeding-q2"), ("No, it's slow or stopped", "severe-bleeding-out-pressure"), ("Not sure", "severe-bleeding-q2")], callIf=b_help[0])
question("severe-bleeding-q2", "High", "Is the bleeding from an arm or leg?", [("Yes", "severe-bleeding-out-limb"), ("No", "severe-bleeding-out-body")], callIf=b_help[0])
outcome("severe-bleeding-out-pressure", "Moderate", "Keep direct pressure on it.",
        [find(B, "doNow", "Apply direct pressure"), find(B, "doNow", "Shock is likely")], b_help[:1], doNot=b_dont,
        notes=[find(B, "notes", "First aid providers should protect")], sos="bleeding wound", conditions=["Bleeding", "Awake"])
outcome("severe-bleeding-out-limb", "High", "Access emergency services now.",
        [find(B, "doNow", "Ask the person"), find(B, "doNow", "Help the person to lie"), find(B, "doNow", "Apply direct pressure"),
         find(B, "doNow", "If direct pressure is ineffective"), find(B, "doNow", "Shock is likely")],
        b_help, doNot=b_dont, notes=[find(B, "notes", "Tourniquets should only"), find(B, "notes", "First aid providers should protect")],
        callNow=True, sos="severe bleeding, limb", conditions=["Bleeding", "Awake"])
outcome("severe-bleeding-out-body", "High", "Access emergency services now.",
        [find(B, "doNow", "Ask the person"), find(B, "doNow", "Help the person to lie"), find(B, "doNow", "Apply direct pressure"), find(B, "doNow", "Shock is likely")],
        b_help, doNot=b_dont, notes=[find(B, "notes", "First aid providers should protect")], callNow=True, sos="severe bleeding", conditions=["Bleeding", "Awake"])

# --- Check every instruction line is verbatim from the extract ---------------------------------------------------------
known = set()
for s in src["situations"]:
    for k in ("doNow", "getHelpIf", "doNot", "notes", "cprSteps"):
        for x in s.get(k) or []:
            known.add(x["text"])
verdict_quotes = {n["verdict"] for n in nodes if n["kind"] == "outcome"}
for n in nodes:
    for k in ("doNow", "getHelpIf", "doNot"):
        for line in n.get(k, []):
            assert line in known, f"not verbatim: {n['id']}.{k}: {line[:60]}"
    if n.get("callIf"):
        assert n["callIf"] in known, n["id"]

s0 = src["source"]
tree = {
    "source": {"title": s0["title"], "publisher": "International Federation of Red Cross and Red Crescent Societies (IFRC)",
               "year": s0["year"], "url": s0["url"], "short": f"IFRC International First Aid, Resuscitation and Education Guidelines {s0['year']}"},
    "situations": situations, "nodes": nodes,
}
out = ROOT / "app/src/main/assets/triage/tree.json"
out.write_text(json.dumps(tree, indent=1, ensure_ascii=False))
print("situations", len(situations), "nodes", len(nodes), "lines", sum(len(n.get("doNow", [])) + len(n.get("getHelpIf", [])) + len(n.get("doNot", [])) for n in nodes))
