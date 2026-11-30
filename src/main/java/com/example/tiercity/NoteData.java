package com.example.tiercity;

/** 자동 생성(tools/notes/make_notes.py). 쪽지 연작·단편 목록. 글은 lang의 note.tiercity.<id>.<편>. */
final class NoteData {
    private NoteData() {}

    /** kind: 0 낡은 쪽지, 1 일기장 낱장, 2 인쇄된 공고, 3 기록지. single이면 단편(parts 1). */
    record Entry(String id, String layer, int kind, int parts, boolean single) {}

    static final Entry[] ALL = {
            new Entry("soldier", "ruins", 1, 5, false),
            new Entry("evac", "ruins", 2, 3, false),
            new Entry("family", "city", 1, 5, false),
            new Entry("radio", "city", 3, 4, false),
            new Entry("engineer", "facility", 3, 5, false),
            new Entry("station", "facility", 2, 3, false),
            new Entry("last", "summit", 1, 3, false),
            new Entry("child", "ruins", 0, 1, true),
            new Entry("ticket", "ruins", 2, 1, true),
            new Entry("shopping", "ruins", 0, 1, true),
            new Entry("wait", "ruins", 0, 1, true),
            new Entry("school", "city", 2, 1, true),
            new Entry("soup", "city", 0, 1, true),
            new Entry("cat", "city", 2, 1, true),
            new Entry("letter", "city", 1, 1, true),
            new Entry("roster", "facility", 2, 1, true),
            new Entry("label", "facility", 3, 1, true),
            new Entry("feeding", "facility", 2, 1, true),
            new Entry("sub", "facility", 0, 1, true),
            new Entry("snow", "summit", 0, 1, true)
    };
}
