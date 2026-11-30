"""쪽지·일기(item tiercity:note)의 글, 연작 목록(NoteData.java), 아이템 그림·모델을 만든다.

글을 고치거나 더할 때는 이 파일만 고치고 다시 돌린다:  python tools/notes/make_notes.py
- 연작(series): 같은 사람이 남긴 이어지는 글. 플레이어마다 1편부터 순서대로 읽힌다(처음 읽을 때 다음 편이 정해짐).
- 단편(single): 따로 떨어진 짧은 글. 아직 안 읽은 것부터 나온다.
- kind: 0 낡은 쪽지, 1 일기장 낱장, 2 인쇄된 공고, 3 기록지(그림과 읽기 화면 모양이 다름).
- layer: 루트 테이블 층(ruins 1층 폐허, city 2층 도시, facility 3층 시설, summit 맨 위층).
글은 모두 이 모드를 위해 새로 쓴 것(원작 대사 아님).
"""
import json, os, sys

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
sys.path.insert(0, os.path.join(ROOT, "tools", "textures"))
from make_furniture import Img, ASSETS  # noqa: E402

PAPER, DIARY, NOTICE, LOG = 0, 1, 2, 3

# (id, layer, kind, 제목(ko, en), [(본문 ko, 본문 en), ...])
SERIES = [
    ("soldier", "ruins", DIARY, ("경비대 병사의 수첩", "A Guard's Notebook"), [
        ("배치 첫날. 아래층 경비라고 들었는데, 지킬 사람이 없다. 거리는 빈집뿐이다.\n분대장은 그래도 순찰은 돌라고 한다. 지도에 없는 골목이 너무 많다.",
         "First day on post. They said we'd be guarding the lower district, but there's no one left to guard. Just empty houses.\nThe squad leader says we patrol anyway. Too many alleys that aren't on the map."),
        ("보급 트럭이 사흘째 오지 않는다. 전투식량을 반으로 쪼개 먹기로 했다. 맛까지 반으로 줄지는 않아서 다행이다.\n밤에 위쪽 판에서 쿵 하는 소리가 났다. 무슨 소리인지 아무도 묻지 않는다.",
         "Third day without the supply truck. We've started splitting rations in half. At least the taste didn't get cut in half too.\nSomething boomed on the deck above us last night. Nobody asked what it was."),
        ("검문소에서 처음으로 사람을 만났다. 노인 혼자 수레를 끌고 위층으로 가겠다고 했다.\n통행증은 없었지만 그냥 보내 줬다. 막아야 할 이유가 떠오르지 않았다.",
         "Met someone at the checkpoint for the first time. An old man pulling a cart, alone, on his way to the upper level.\nNo pass. I let him through. I couldn't think of a reason not to."),
        ("야포 사격 연습을 했다. 표적은 아무도 살지 않는 건물.\n포탄이 아깝다고 했더니 분대장이 웃었다. 우리가 무엇을 지키는지, 이제는 분대장도 모르는 것 같다.",
         "Artillery practice today. The target was a building nobody lives in.\nI said it was a waste of shells and the squad leader laughed. I don't think even he knows what we're guarding anymore."),
        ("부대가 해산됐다. 명령서 한 장이 전부였다. 다들 위로 간다고 한다.\n나는 이 수첩을 여기 두고 간다. 누군가 읽는다면, 이 거리에도 사람이 있었다는 것만 알아 주면 된다.",
         "The unit's been disbanded. One sheet of orders, that was all. Everyone says they're heading up.\nI'm leaving this notebook here. If someone reads it, I only want them to know there were people on this street too."),
    ]),
    ("evac", "ruins", NOTICE, ("아래층 주민 대피 공고", "Lower District Evacuation Notice"), [
        ("공고 제1호\n아래층 주민은 이달 말까지 지정된 승강 통로를 통해 위층으로 이동한다.\n짐은 한 사람당 가방 하나. 가축과 큰 가구는 두고 간다. 순서는 구역 번호를 따른다.",
         "Notice No. 1\nResidents of the lower district will move to the upper level through the designated lift shafts by the end of the month.\nOne bag per person. Livestock and large furniture stay behind. Order of departure follows district number."),
        ("공고 제2호\n승강 통로 고장으로 대피 일정이 늦어진다.\n대기 중인 주민은 배급소에서 식량을 받을 것. 줄을 서지 않는 사람에게는 배급하지 않는다.",
         "Notice No. 2\nThe evacuation is delayed due to a lift shaft failure.\nWaiting residents will collect food at the ration office. No rations for those who do not queue."),
        ("공고 제3호\n남은 주민은 각자 위층으로 이동할 것. 배급소는 오늘로 문을 닫는다. 이후의 안전은 보장하지 않는다.\n\n(밑에 누군가 연필로 적었다: 그럼 지금까지는 보장했었나?)",
         "Notice No. 3\nRemaining residents are to make their own way to the upper level. The ration office closes today. Safety is no longer guaranteed.\n\n(Someone has added in pencil underneath: So it was guaranteed until now?)"),
    ]),
    ("family", "city", DIARY, ("3동 12호의 일기", "Diary from Block 3, Unit 12"), [
        ("오늘도 하늘 판이 제시간에 밝아졌다. 아래층에서 올라온 사람들이 옆집에 들어왔다. 아이가 둘.\n인사를 했더니 고개만 숙였다. 아직 낯선가 보다.",
         "The sky panels brightened on time again today. People from the lower district moved in next door. Two children.\nI said hello and they only bowed their heads. Still strangers here, I suppose."),
        ("배급 생선이 또 그 생선이다. 하얗고 통통하고 아무 맛도 없는 생선.\n남편은 이름도 없는 생선이라고 투덜댔다. 아이들은 그래도 잘 먹는다. 옆집 아이들도 불러서 같이 먹였다.",
         "The ration fish is that fish again. White, plump, and tastes of nothing.\nMy husband grumbled that it doesn't even have a name. The children eat it happily anyway. We had the neighbours' kids over to eat with us."),
        ("정전이 잦아졌다. 밤에 창마다 불이 꺼지면 이 도시가 생각보다 크다는 걸 알게 된다.\n불 켜진 창을 세어 보니 열다섯 개. 지난달에는 백 개도 넘었다.",
         "The blackouts come more often now. When every window goes dark at night you realise how big this city really is.\nI counted the lit windows: fifteen. Last month there were over a hundred."),
        ("옆집이 떠났다. 문 앞에 아이들이 그린 그림이 붙어 있었다.\n우리 집과 자기 집 사이에 전선이 이어져 있고, 그 전선 위에 새가 앉아 있는 그림. 새는 본 적도 없을 텐데.",
         "The family next door has left. There was a drawing taped to their door.\nA power line running from our place to theirs, and a bird sitting on the wire. They can't ever have seen a bird."),
        ("오늘은 하늘 판이 밝아지지 않았다. 다들 창밖을 보다가 아무 말 없이 짐을 쌌다.\n우리도 내일 위로 간다. 이 일기장은 무거워서 두고 간다. 가볍게 살기로 했다.",
         "The sky panels didn't light up today. Everyone stared out of their windows, then packed without a word.\nWe go up tomorrow too. This diary is heavy, so it stays. We've decided to travel light."),
    ]),
    ("radio", "city", LOG, ("도시 방송 원고", "City Broadcast Scripts"), [
        ("아침 방송 원고\n좋은 아침입니다. 오늘 하늘 밝기는 평소와 같습니다. 3구역 배급소는 정오에 문을 엽니다.\n오늘의 노래는… (곡 이름이 적힌 줄은 지워져 있다)",
         "Morning broadcast\nGood morning. Sky brightness today is normal. The District 3 ration office opens at noon.\nToday's song is... (the line with the title has been rubbed out)"),
        ("저녁 방송 원고\n전력 사정으로 내일부터 방송은 하루 한 번만 나갑니다.\n듣고 계신 분이 있다면, 라디오를 끄지 말고 건전지를 아껴 주세요.",
         "Evening broadcast\nDue to the power situation, from tomorrow we will broadcast only once a day.\nIf you are listening, please don't switch off. Just save your batteries."),
        ("방송 원고(손글씨)\n원고를 써 줄 사람이 없어서 제가 씁니다. 오늘 들어온 소식은 없습니다.\n소식이 없는 것도 소식이라고 국장님이 말씀하셨습니다. 국장님은 지난주에 위로 가셨습니다.",
         "Broadcast script (handwritten)\nThere's no one left to write the scripts, so I'm writing this one. No news came in today.\nThe station chief used to say no news is still news. The chief went up last week."),
        ("마지막 원고\n송신기를 끄기 전에 한 번만 더. 아직 듣는 사람이 있을지 모르겠습니다.\n있다면, 그쪽 하늘은 어떤가요. 여기는 조용합니다. 이만 마칩니다. 안녕히.",
         "Final script\nOne last time before I switch off the transmitter. I don't know if anyone is still listening.\nIf you are: what is the sky like where you are? It's quiet here. That's all. Goodbye."),
    ]),
    ("engineer", "facility", LOG, ("3구역 정비 일지", "Sector 3 Maintenance Log"), [
        ("정비 일지\n냉각탑 2호기 수위 정상. 터빈 소리 정상. 교대 인원 0명.\n기계는 사람이 없어도 잘 돈다. 오히려 사람이 있을 때보다 조용히.",
         "Maintenance log\nCooling tower 2 water level normal. Turbine sound normal. Shift crew: 0.\nThe machines run fine without people. Quieter than when people were here, if anything."),
        ("정비 일지\n화물 열차가 선로 한가운데 섰다. 기관사는 내려서 걸어갔다고 한다.\n다음 명령을 기다리라고 했지만 명령을 내릴 사람이 없다. 열차는 그대로 둔다.",
         "Maintenance log\nA freight train stopped in the middle of the line. They say the driver climbed down and walked off.\nThe order was to wait for further instructions, but there's no one left to give them. The train stays where it is."),
        ("정비 일지\n박물관 관리인이 공룡 뼈의 먼지를 털고 있었다. 누가 보러 오느냐고 물었더니,\n뼈는 보는 사람이 없어도 뼈라고 했다. 맞는 말이다.",
         "Maintenance log\nThe museum caretaker was dusting the dinosaur bones. I asked who was going to come and see them.\nHe said bones are still bones whether anyone looks at them or not. Fair enough."),
        ("정비 일지\n수조의 생선이 늘었다. 먹이 주는 장치는 아직 돈다.\n이 생선들은 우리가 다 떠난 뒤에도 한참 동안 같은 시간에 밥을 먹을 것이다.",
         "Maintenance log\nThere are more fish in the tanks. The feeders still run.\nLong after we're all gone, these fish will go on eating at the same time every day."),
        ("정비 일지(마지막)\n코어 탑의 불빛이 평소보다 밝다. 무엇을 위한 불빛인지 나는 끝내 배우지 못했다.\n공구는 사물함 37번에 넣어 둔다. 다음 사람을 위해.",
         "Maintenance log (final)\nThe core tower is glowing brighter than usual. I never did learn what that light is for.\nI've left the tools in locker 37. For whoever comes next."),
    ]),
    ("station", "facility", NOTICE, ("역 운행 안내", "Station Service Notices"), [
        ("운행 안내\n금일 상행 화물 3편 운휴. 하행 1편 지연.\n여객 열차는 당분간 운행하지 않습니다.",
         "Service notice\nThree upbound freight services cancelled today. One downbound service delayed.\nPassenger trains are suspended until further notice."),
        ("운행 안내\n전 노선 운행 중지. 모든 차량은 현 위치에 정차한 채 대기합니다.\n연료를 아끼기 위해 기관을 끕니다. 운행 재개 일정은 추후 안내합니다.",
         "Service notice\nAll lines suspended. Every train will remain stopped where it stands.\nEngines will be shut down to save fuel. Resumption of service will be announced later."),
        ("(역무원 손글씨)\n시계탑 시계는 매일 감는다. 열차는 오지 않지만 시간은 맞아야 하니까.\n언젠가 누가 와서 지금 몇 시냐고 물으면 대답해 줄 수 있게.",
         "(Station attendant's handwriting)\nI still wind the clock tower every day. No trains come, but the time ought to be right.\nSo that if someone ever turns up and asks what time it is, there's an answer."),
    ]),
    ("last", "summit", DIARY, ("꼭대기에 오른 사람의 기록", "Notes from the Top"), [
        ("드디어 맨 위층. 눈뿐이다. 발자국은 내 것밖에 없다.\n이렇게 높이 올라온 사람은 많지 않았을 것이다. 아니면 다들 왔다가 눈에 덮였거나.",
         "The top level at last. Nothing but snow. The only footprints are mine.\nNot many people can have climbed this high. Or they did, and the snow covered them."),
        ("검은 돌기둥들이 서 있다. 글씨도 문도 없다.\n손을 대 보니 생각보다 차갑지 않았다. 이상하게도 그 위에만은 눈이 쌓이지 않는다.",
         "Black stone pillars stand here. No writing, no doors.\nWhen I touched one it wasn't as cold as I expected. Strangely, snow never settles on them."),
        ("더 올라갈 곳이 없다. 생각했던 것만큼 무섭지는 않다.\n가져온 마지막 전투식량을 반으로 나눠 반은 여기 둔다. 다음에 올라올 누군가를 위해. 맛은 별로지만.",
         "There's nowhere higher to go. It isn't as frightening as I thought it would be.\nI've split my last ration and I'm leaving half here, for whoever climbs up next. It doesn't taste of much, though."),
    ]),
]

# (id, layer, kind, 제목(ko, en), (본문 ko, 본문 en))
SINGLES = [
    ("child", "ruins", PAPER, ("아이가 쓴 쪽지", "A Child's Note"),
     ("엄마한테.\n고양이 밥은 내가 줬어. 창문 밖에 놔뒀어. 돌아오면 같이 찾자.",
      "To Mum.\nI fed the cat. I left it outside the window. Let's look for her together when you're back.")),
    ("ticket", "ruins", NOTICE, ("배급표", "Ration Card"),
     ("배급표\n이름: (지워짐)\n빵 1, 통조림 1, 연료 0\n다음 배급일: (빈칸)",
      "Ration card\nName: (rubbed out)\nBread 1, tins 1, fuel 0\nNext issue date: (blank)")),
    ("shopping", "ruins", PAPER, ("장 볼 것", "Shopping List"),
     ("살 것: 실, 초, 성냥, 감자(있으면), 약(없겠지만), 새 신발 끈",
      "To get: thread, candles, matches, potatoes (if any), medicine (there won't be), new shoelaces")),
    ("wait", "ruins", PAPER, ("벽에 붙은 쪽지", "Note Pinned to a Wall"),
     ("여기서 기다릴게. 하늘이 세 번 밝아질 때까지.\n그다음엔 위로 간다. 따라와.",
      "I'll wait here until the sky has brightened three times.\nAfter that I'm going up. Follow me.")),
    ("school", "city", NOTICE, ("학교 알림", "School Notice"),
     ("학교 알림\n다음 주부터 휴교합니다. 교과서는 반납하지 않아도 됩니다. 집에서 읽어 두세요.\n다시 만나는 날까지.",
      "School notice\nThe school closes from next week. Textbooks need not be returned. Keep reading them at home.\nUntil we meet again.")),
    ("soup", "city", PAPER, ("수프 만드는 법", "How to Make Soup"),
     ("따뜻한 수프 만드는 법\n그릇에 물을 붓고 전투식량을 잘게 부숴 넣는다. 생선이 있으면 더 좋다.\n오래 끓일수록 맛있다. 연료가 남는다면.",
      "How to make warm soup\nPour water into a bowl and crumble in a ration. Better still with fish.\nThe longer it simmers, the better it tastes. If you have fuel to spare.")),
    ("cat", "city", NOTICE, ("고양이를 찾습니다", "Lost Cat"),
     ("고양이를 찾습니다\n하얀 털, 꼬리 끝만 검음. 이름을 불러도 오지 않음(원래 그럼).\n보신 분은 3구역 빵집으로.",
      "Lost cat\nWhite fur, only the tip of the tail is black. Doesn't come when called (never did).\nIf seen, please tell the District 3 bakery.")),
    ("letter", "city", DIARY, ("보내지 못한 편지", "An Unsent Letter"),
     ("위층은 춥대. 그래서 네 목도리는 내가 가지고 있을게.\n돌려받고 싶으면 따라 올라와.",
      "They say it's cold up there. So I'm keeping your scarf.\nIf you want it back, you'll have to come up after me.")),
    ("roster", "facility", NOTICE, ("교대 근무표", "Shift Roster"),
     ("교대 근무표\n1조: (빈칸)  2조: (빈칸)  3조: (빈칸)\n비고: 전원 위층 발령.",
      "Shift roster\nCrew 1: (blank)  Crew 2: (blank)  Crew 3: (blank)\nRemarks: all staff reassigned upstairs.")),
    ("label", "facility", LOG, ("전시 설명 초안", "Exhibit Label (Draft)"),
     ("전시 설명(초안)\n이 동물은 아주 오래전 이 땅을 걸었다. 목이 길어 높은 곳의 잎을 먹었다고 한다.\n우리 도시의 어느 층보다도 오래된 생물이다.",
      "Exhibit label (draft)\nThis animal walked the earth a very long time ago. Its long neck let it eat leaves from high places.\nIt is older than any level of our city.")),
    ("feeding", "facility", NOTICE, ("먹이 시간표", "Feeding Schedule"),
     ("먹이 시간표\n하루 두 번, 종이 울리면.\n너무 많이 주지 말 것. 이 생선은 배가 불러도 계속 먹는다.",
      "Feeding schedule\nTwice a day, when the bell rings.\nDo not overfeed. These fish keep eating even when they're full.")),
    ("sub", "facility", PAPER, ("잠수함 승무원의 쪽지", "A Submariner's Note"),
     ("출항 명령은 끝내 오지 않았다. 바다가 어디 있는지 아는 사람도 없다.\n그래도 우리는 매일 갑판을 닦았다.",
      "The order to sail never came. Nobody even knows where the sea is.\nWe swabbed the deck every day all the same.")),
    ("snow", "summit", PAPER, ("눈 속의 종이", "Paper in the Snow"),
     ("눈 위에 남겨진 종이. 글씨는 거의 번졌다. 읽을 수 있는 건 한 줄뿐.\n'…눈이 이렇게 조용한 줄은 몰랐다.'",
      "A sheet left on the snow. The ink has nearly all run. Only one line can still be read.\n'...I never knew snow could be this quiet.'")),
]

KIND_NAMES = [("낡은 쪽지", "Old Note"), ("일기장 낱장", "Diary Page"), ("인쇄된 공고", "Printed Notice"), ("기록지", "Log Sheet")]


def write_lang():
    for lang, i in (("ko_kr", 0), ("en_us", 1)):
        p = os.path.join(ASSETS, "lang", lang + ".json")
        d = json.load(open(p, encoding="utf-8"))
        d = {k: v for k, v in d.items() if not k.startswith("note.tiercity.")}
        d["item.tiercity.note"] = KIND_NAMES[0][i]
        for k, n in enumerate(KIND_NAMES):
            d["item.tiercity.note.kind%d" % k] = n[i]
        d["item.tiercity.note.unread"] = ["우클릭: 읽기", "Right-click to read"][i]
        d["item.tiercity.note.part"] = ["%s편 / 전 %s편", "Part %s of %s"][i]
        d["item.tiercity.note.titled"] = "%s (%s/%s)"
        d["note.tiercity.close"] = ["아무 데나 누르면 닫힘", "Click anywhere to close"][i]
        for sid, layer, kind, title, parts in SERIES:
            d["note.tiercity.%s.title" % sid] = title[i]
            for n, body in enumerate(parts, 1):
                d["note.tiercity.%s.%d" % (sid, n)] = body[i]
        for sid, layer, kind, title, body in SINGLES:
            d["note.tiercity.%s.title" % sid] = title[i]
            d["note.tiercity.%s.1" % sid] = body[i]
        with open(p, "w", encoding="utf-8", newline="\n") as f:
            json.dump(d, f, ensure_ascii=False, indent=2)
            f.write("\n")


def write_java():
    rows = []
    for sid, layer, kind, title, parts in SERIES:
        rows.append('            new Entry("%s", "%s", %d, %d, false)' % (sid, layer, kind, len(parts)))
    for sid, layer, kind, title, body in SINGLES:
        rows.append('            new Entry("%s", "%s", %d, 1, true)' % (sid, layer, kind))
    src = '''package com.example.tiercity;

/** 자동 생성(tools/notes/make_notes.py). 쪽지 연작·단편 목록. 글은 lang의 note.tiercity.<id>.<편>. */
final class NoteData {
    private NoteData() {}

    /** kind: 0 낡은 쪽지, 1 일기장 낱장, 2 인쇄된 공고, 3 기록지. single이면 단편(parts 1). */
    record Entry(String id, String layer, int kind, int parts, boolean single) {}

    static final Entry[] ALL = {
%s
    };
}
''' % ",\n".join(rows)
    with open(os.path.join(ROOT, "src", "main", "java", "com", "example", "tiercity", "NoteData.java"), "w", encoding="utf-8", newline="\n") as f:
        f.write(src)


def icons():
    """16x16 아이템 그림 넷: 접힌 쪽지, 줄 쳐진 일기장 낱장(찢긴 왼쪽), 머리띠와 붉은 도장의 공고, 집게 달린 기록지."""
    C, C2, INK, EDGE = (222, 210, 178), (196, 182, 146), (84, 70, 58), (150, 132, 100)

    def sheet(x0, y0, x1, y1, base, seed):
        t = Img(16, 16, (0, 0, 0, 0), seed, 0)
        t.rect(x0, y0, x1, y1, base, 6, seed)
        t.frame(x0, y0, x1, y1, EDGE)
        return t

    t = sheet(3, 2, 12, 13, C, 41)                       # 0 낡은 쪽지: 접힌 자국과 손글씨 몇 줄, 구겨진 모서리
    for x in range(4, 12):
        t.put(x, 7, C2)
    for y, (a, b) in zip((4, 5, 9, 10, 11), ((4, 10), (4, 8), (4, 11), (4, 9), (4, 7))):
        for x in range(a, b + 1, 1 if y % 2 else 2):
            t.put(x, y, INK)
    t.put(12, 2, (0, 0, 0, 0)); t.put(11, 2, EDGE); t.put(12, 3, EDGE)
    t.save(os.path.join(ASSETS, "textures", "item", "note_paper.png"))

    t = sheet(3, 1, 13, 14, (230, 222, 196), 42)         # 1 일기장 낱장: 푸른 줄, 붉은 여백선, 찢긴 왼쪽
    for y in range(3, 14, 2):
        for x in range(4, 13):
            t.put(x, y, (150, 170, 196))
    for y in range(2, 14):
        t.put(5, y, (196, 110, 100))
    for y in range(1, 15, 2):
        t.put(3, y, (0, 0, 0, 0))
    for y, b in ((4, 11), (6, 12), (8, 9), (10, 12)):
        for x in range(7, b):
            if (x + y) % 3:
                t.put(x, y, INK)
    t.save(os.path.join(ASSETS, "textures", "item", "note_diary.png"))

    t = sheet(2, 2, 13, 13, (232, 228, 214), 43)         # 2 공고: 검은 머리띠, 인쇄 줄, 붉은 도장
    t.rect(3, 3, 12, 4, (60, 58, 56))
    for y in (6, 8, 10):
        for x in range(4, 12):
            t.put(x, y, (110, 106, 100))
    for (x, y) in ((10, 10), (11, 10), (10, 11), (11, 11), (9, 11), (12, 10)):
        t.put(x, y, (176, 60, 52))
    t.save(os.path.join(ASSETS, "textures", "item", "note_notice.png"))

    t = Img(16, 16, (0, 0, 0, 0), 44, 0)                 # 3 기록지: 갈색 판 + 모눈 종이 + 쇠 집게
    t.rect(2, 2, 13, 14, (120, 86, 56), 6, 44)
    t.rect(3, 4, 12, 13, (226, 224, 210), 4, 45)
    for y in range(5, 13, 2):
        for x in range(3, 13):
            t.put(x, y, (168, 186, 170))
    for x in range(5, 12, 3):
        for y in range(4, 14):
            t.put(x, y, (168, 186, 170))
    t.rect(6, 1, 9, 3, (150, 150, 156))
    t.put(7, 1, (200, 200, 206))
    t.save(os.path.join(ASSETS, "textures", "item", "note_log.png"))

    names = ["note_paper", "note_diary", "note_notice", "note_log"]
    for n in names:
        with open(os.path.join(ASSETS, "models", "item", n + ".json"), "w", encoding="utf-8") as f:
            json.dump({"parent": "minecraft:item/generated", "textures": {"layer0": "tiercity:item/" + n}}, f, indent=1)
    with open(os.path.join(ASSETS, "models", "item", "note.json"), "w", encoding="utf-8") as f:
        json.dump({"parent": "minecraft:item/generated", "textures": {"layer0": "tiercity:item/note_paper"},
                   "overrides": [{"predicate": {"tiercity:kind": round(k / 10 - 0.05, 2)}, "model": "tiercity:item/" + names[k]} for k in (1, 2, 3)]},
                  f, indent=1)


if __name__ == "__main__":
    write_lang()
    write_java()
    icons()
    print("ok", len(SERIES), "series", sum(len(s[4]) for s in SERIES), "parts", len(SINGLES), "singles")
