package com.family.app.helper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.locks.ReentrantLock;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import com.family.app.member.Role;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ClassPathResource;

/** 설명서를 제목마다 나누어 두고, 질문과 뜻이 가까운 항목을 찾는다. 항목이 70개쯤이라 벡터 DB 없이 모두 견준다. */
class ManualSearch {

    /** @param only 이 역할만 할 수 있는 일. 누구나 할 수 있으면 null */
    record Item(String title, Role only, String body) {
    }

    /** 이보다 멀면 찾지 못한 것으로 한다. 질문 묶음으로 재서 정했다(HelperQualityTest). */
    static final double NEAR = 0.55;
    static final int SHOWN = 3;

    private static final Logger log = LoggerFactory.getLogger(ManualSearch.class);
    private static final Pattern HEADING = Pattern.compile("(?m)^#{2,3} (?:\\d+\\. )?(.+?)(?: \\[(살림지기|구성원)])?$");
    /** 한꺼번에 많이 보내면 CPU가 두 개뿐인 서버에서는 한 번의 제한 시간(write-timeout)에 가까워진다. */
    private static final int AT_ONCE = 8;

    /** 견줄 글 하나. 제목이나 "이렇게도 물어요"이면 name이 참이고, 본문이면 거짓이다. */
    private record Entry(Item item, boolean name, float[] vector) {
    }

    private record Scored(Item item, double score) {
    }

    private final HelperModel model;
    private final List<Item> items = split(read("manual.md"));
    private final ReentrantLock preparing = new ReentrantLock();
    private volatile List<Entry> entries;

    ManualSearch(HelperModel model) {
        this.model = model;
    }

    static String read(String file) {
        try {
            return new ClassPathResource(file).getContentAsString(StandardCharsets.UTF_8).replace("\r\n", "\n");
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    static List<Item> split(String text) {
        List<Item> items = new ArrayList<>();
        Matcher heading = HEADING.matcher(text);
        boolean more = heading.find();
        while (more) {
            String title = heading.group(1);
            Role only = heading.group(2) == null ? null : heading.group(2).equals("살림지기") ? Role.KEEPER : Role.MEMBER;
            int start = heading.end();
            more = heading.find();
            String body = text.substring(start, more ? heading.start() : text.length()).strip();
            if (!body.isEmpty()) {
                items.add(new Item(title, only, body));
            }
        }
        return items;
    }

    boolean isReady() {
        return entries != null;
    }

    Item named(String title) {
        return items.stream().filter(i -> i.title().equals(title)).findFirst().orElseThrow();
    }

    /** 설명서를 미리 숫자로 바꿔둔다. 이미 했거나 다른 스레드가 하고 있으면 아무것도 하지 않는다. */
    void prepare() {
        if (isReady() || !preparing.tryLock()) {
            return;
        }
        try {
            if (!isReady()) {
                entries = embedAll();
            }
        } catch (Exception e) {
            log.warn("도우미가 설명서를 읽지 못했다: {}", e.getClass().getName());
        } finally {
            preparing.unlock();
        }
    }

    private List<Entry> embedAll() throws Exception {
        Map<String, String> asks = split(read("manual-asks.md")).stream().collect(Collectors.toMap(Item::title, Item::body));
        record Text(Item item, boolean name, String text) {
        }
        List<Text> texts = new ArrayList<>();
        for (Item item : items) {
            texts.add(new Text(item, true, item.title()));
            texts.add(new Text(item, false, item.title() + "\n" + item.body()));
            asks.getOrDefault(item.title(), "").lines().map(l -> l.replaceFirst("^- ", "")).forEach(l -> texts.add(new Text(item, true, l)));
        }
        List<Entry> made = new ArrayList<>();
        for (int i = 0; i < texts.size(); i += AT_ONCE) {
            List<Text> some = texts.subList(i, Math.min(i + AT_ONCE, texts.size()));
            List<float[]> vectors = model.embed(some.stream().map(Text::text).toList());
            for (int k = 0; k < some.size(); k++) {
                made.add(new Entry(some.get(k).item(), some.get(k).name(), vectors.get(k)));
            }
        }
        return made;
    }

    /** 가까운 것부터 세 개까지. 점수는 제목 쪽에서 가장 가까운 것과 본문을 반씩 더한다. 가까운 것이 없으면 비어 있다. */
    List<Item> find(String question) throws Exception {
        float[] asked = model.embed(List.of(question)).getFirst();
        Map<Item, List<Entry>> byItem = entries.stream().collect(Collectors.groupingBy(Entry::item));
        List<Scored> near = byItem.entrySet().stream()
                .map(e -> new Scored(e.getKey(), (nearest(e.getValue(), true, asked) + nearest(e.getValue(), false, asked)) / 2))
                .sorted(Comparator.comparingDouble(Scored::score).reversed()).limit(SHOWN).toList();
        return near.getFirst().score() < NEAR ? List.of() : near.stream().map(Scored::item).toList();
    }

    private static double nearest(List<Entry> entries, boolean name, float[] asked) {
        return entries.stream().filter(e -> e.name() == name).mapToDouble(e -> dot(e.vector(), asked)).max().orElseThrow();
    }

    private static double dot(float[] a, float[] b) {
        double sum = 0;
        for (int i = 0; i < a.length; i++) {
            sum += a[i] * b[i];
        }
        return sum;
    }
}
