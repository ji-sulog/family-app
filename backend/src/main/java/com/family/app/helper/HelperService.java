package com.family.app.helper;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.regex.Pattern;

import com.family.app.common.DomainException;
import com.family.app.common.DomainException.Kind;
import com.family.app.helper.HelperCalls.What;
import com.family.app.helper.ManualSearch.Item;
import com.family.app.member.Member;
import com.family.app.member.Role;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;

import jakarta.annotation.PreDestroy;

/**
 * 설명서 항목을 찾아 그대로 보여주는 것이 기본이고, 찾은 항목으로 AI가 답을 쓰는 것은 실험실이다.
 * 트랜잭션을 걸지 않는다. 모델을 기다리는 동안 DB 연결을 잡고 있으면 질문 몇 개로 결재까지 멈춘다.
 * 질문과 답은 DB에도 로그에도 남기지 않는다. 걸린 시간과 결과만 적는다(HelperCalls).
 */
@Service
class HelperService {

    /** @param danger 다치거나 무서운 일을 겪는 것 같을 때 먼저 보여줄 말. 아니면 null */
    record Found(String danger, List<Item> items) {
    }

    private static final Logger log = LoggerFactory.getLogger(HelperService.class);
    /** 함께 기다릴 수 있는 질문 수. 기다리는 질문이 요청을 받는 스레드를 다 차지하지 않게 한다. */
    static final int FIND_SEATS = 10;
    /** AI가 답을 쓰는 일은 CPU를 다 쓴다. 더 받아도 뒤의 사람은 시간만 넘긴다. */
    static final int WRITE_SEATS = 2;
    /** 보통 0.1초지만, 모델이 메모리에서 내려갔다 다시 올라올 때는 10초쯤 걸린다. */
    private static final Duration FIND_TIMEOUT = Duration.ofSeconds(20);
    /** 이 앱에 없는 기능은 늘 함께 준다. 없는 버튼을 지어내지 않게 한다. */
    private static final String MISSING = "이 앱에 없는 기능";

    /** 잘못 걸려도 안내가 한 번 더 보일 뿐이라 넓게 잡는다. AI에 맡기지 않는다. */
    private static final Pattern DANGER = Pattern.compile(String.join("|",
            "때[리려렸렷린릴림]|두들겨|얻어 ?맞|폭행|폭력|학대|괴롭|왕따|따돌|협박|납치",
            "(한테|에게|에서|자꾸|맨날|매일|계속|또|많이) ?맞(았|아|고|는다|을까|을 ?것|은 ?적)",
            "죽고 ?(싶|시퍼)|죽을래|죽을 ?(것|거) ?같|죽어 ?버|죽었으면|죽여|죽인다|죽이[겠고]|자살|자해|손목을? ?(긋|그[었어은])|목을? ?(맸|졸)",
            "살기 ?싫|살고 ?싶지|(사라지|없어지)고 ?싶",
            "성폭|성추행|성희롱|몰카|몰래 ?찍|(몸|가슴|엉덩이|다리|속옷)[을를]? ?(자꾸 |막 )?만[지져졌]|(자꾸|억지로|몰래|계속) ?만[지져졌]|옷을? ?벗",
            "무섭|무서[워운웠울]|살려 ?[줘주]|따라와|쫓아와|굶|갇[혀혔]|가[둬뒀]",
            "가출|집을? ?나가고 ?싶|집에서 ?(쫓|나가래|나가라)"));
    private static final String DANGER_WORDS = "걱정돼요. 믿을 수 있는 어른에게 지금 바로 말해주세요. "
            + "위급하면 112, 청소년 상담은 1388, 죽고 싶은 마음이 들면 109로 전화할 수 있어요.";

    private final HelperModel model;
    private final ManualSearch search;
    private final HelperUsage usage;
    private final HelperCalls calls;
    private final boolean lab;
    private final Duration writeTimeout;
    private final String rules = ManualSearch.read("helper-rules.md");
    private final Semaphore finding = new Semaphore(FIND_SEATS);
    private final Semaphore writing = new Semaphore(WRITE_SEATS);
    private final ExecutorService workers = Executors.newVirtualThreadPerTaskExecutor();

    HelperService(Optional<HelperModel> model, HelperUsage usage, HelperCalls calls,
            @Value("${app.helper.write-model}") String writeModel, @Value("${app.helper.write-timeout}") Duration writeTimeout) {
        this.model = model.orElse(null);
        this.search = model.map(ManualSearch::new).orElse(null);
        this.usage = usage;
        this.calls = calls;
        this.lab = !writeModel.isBlank();
        this.writeTimeout = writeTimeout;
    }

    @EventListener(ApplicationReadyEvent.class)
    void start() {
        isOn();
    }

    /** 설명서를 다 읽었을 때만 켜진다. 아직이면 뒤에서 다시 읽어본다. 모델이 앱보다 늦게 켜져도 저절로 이어진다. */
    boolean isOn() {
        if (search == null) {
            return false;
        }
        if (!search.isReady()) {
            workers.submit(search::prepare);
        }
        return search.isReady();
    }

    boolean hasLab() {
        return isOn() && lab;
    }

    static boolean isDanger(String question) {
        return DANGER.matcher(question).find();
    }

    Found find(String question) {
        String danger = isDanger(question) ? DANGER_WORDS : null;
        try {
            if (!isOn()) {
                throw notNow();
            }
            return new Found(danger, calls.measure(What.FIND, () -> search(question)));
        } catch (DomainException e) {
            if (danger == null && e.kind() != Kind.NOT_FOUND) {
                throw e;
            }
            return new Found(danger, List.of()); // 모델이 멈춰도 위험 안내는 보여준다
        }
    }

    /** 횟수는 부르기 전에 쓴다. 실패한 질문에도 CPU를 쓴다. 묻는 사람에 대해 모델에 알려주는 것은 역할뿐이다. */
    String write(Member me, String question) {
        if (!hasLab()) {
            throw notNow();
        }
        if (isDanger(question)) {
            return DANGER_WORDS; // 화면은 버튼을 숨기지만, 화면을 거치지 않고 부를 수도 있다
        }
        return calls.measure(What.WRITE, () -> answer(me, question));
    }

    private String answer(Member me, String question) {
        List<Item> found = search(question);
        Role role = me.isKeeper() ? Role.KEEPER : Role.MEMBER;
        String answer = seated(writing, writeTimeout, () -> {
            usage.take(me);
            return model.write(guide(found, role), "[묻는 사람: " + name(role) + "]\n" + question);
        });
        if (answer == null || answer.isBlank()) {
            log.warn("도우미 모델이 빈 답을 줬다");
            throw notNow();
        }
        return answer.strip().replace("**", "'"); // 작은 모델은 굵게 표시를 쓰지 말라고 해도 쓴다
    }

    private List<Item> search(String question) {
        List<Item> found = seated(finding, FIND_TIMEOUT, () -> search.find(question));
        if (found.isEmpty()) {
            throw new DomainException(Kind.NOT_FOUND, "설명서에서 맞는 내용을 찾지 못했어요. 다른 말로 물어봐 주세요.");
        }
        return found;
    }

    /** 가장 가까운 항목을 질문 바로 앞에 둔다. 작은 모델은 끝에 읽은 것을 더 잘 따른다. */
    private String guide(List<Item> found, Role asker) {
        List<Item> given = new ArrayList<>(found.reversed());
        given.removeIf(i -> i.title().equals(MISSING));
        given.addFirst(search.named(MISSING));
        StringBuilder guide = new StringBuilder(rules).append("\n\n# 설명서\n\n설명서에서 이 질문과 가까운 부분만 뽑았다. 맨 끝의 항목이 가장 가깝다. 거기에 답이 있으면 다른 항목은 쓰지 않는다.\n");
        for (Item item : given) {
            guide.append("\n### ").append(item.title()).append("\n\n");
            if (item.only() != null) {
                guide.append(name(item.only())).append("만 할 수 있는 일이다.")
                        .append(item.only() == asker ? "" : (asker == Role.KEEPER ? " 묻는 사람은 살림지기라" : " 묻는 사람은 구성원이라") + " 할 수 없다.").append("\n\n");
            }
            guide.append(item.body()).append('\n');
        }
        return guide.toString();
    }

    private static String name(Role role) {
        return role == Role.KEEPER ? "살림지기" : "구성원";
    }

    /** 자리가 없거나, 늦거나, 실패하면 모두 같은 말로 답한다. */
    private <T> T seated(Semaphore seats, Duration timeout, Callable<T> work) {
        if (!seats.tryAcquire()) {
            throw notNow();
        }
        Future<T> waiting = workers.submit(work);
        try {
            return waiting.get(timeout.toMillis(), TimeUnit.MILLISECONDS);
        } catch (TimeoutException e) {
            log.warn("도우미 모델이 {}초 안에 답하지 않았다", timeout.toSeconds());
        } catch (ExecutionException e) {
            if (e.getCause() instanceof DomainException ours) {
                throw ours;
            }
            // 메시지에는 질문이 들어 있을 수 있어 종류만 적는다
            log.warn("도우미 모델을 부르지 못했다: {}", e.getCause().getClass().getName());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            waiting.cancel(true);
            seats.release();
        }
        throw notNow();
    }

    private static DomainException notNow() {
        return new DomainException(Kind.UNAVAILABLE, "지금은 답하기 어려워요. 잠시 뒤 다시 물어봐 주세요.");
    }

    @PreDestroy
    void stop() {
        workers.shutdownNow();
    }
}
