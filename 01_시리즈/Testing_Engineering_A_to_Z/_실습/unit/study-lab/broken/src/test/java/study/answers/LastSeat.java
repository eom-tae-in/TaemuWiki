package study.answers;

import java.util.*;
import java.util.concurrent.*;

/** 연습문제 28. 한 자리 남은 강의에 두 사람이 신청해요. 만나는 자리를 어디에 두느냐에 따라 무엇이 드러날까요? */
public class LastSeat {
    interface Course { boolean take(Runnable afterRead); }
    static class Checked implements Course {
        int left = 1;
        public boolean take(Runnable afterRead) { int seen = left; afterRead.run(); if (seen == 0) return false; left = seen - 1; return true; }
    }
    static class Locked extends Checked { @Override public synchronized boolean take(Runnable afterRead) { return super.take(afterRead); } }

    public static void main(String[] args) throws Exception {
        System.out.println("잠그지 않은 코드, 읽은 뒤에 만남: " + race(new Checked(), true));
        System.out.println("잠근 코드, 읽은 뒤에 만남:        " + race(new Locked(), true));
        System.out.println("잠근 코드, 출발선에서 만남:      " + race(new Locked(), false));
    }
    static List<String> race(Course course, boolean insideRead) throws Exception {
        var meet = new CyclicBarrier(2);
        Runnable wait = () -> { try { meet.await(1, TimeUnit.SECONDS); } catch (Exception e) { throw new CompletionException(e.getClass().getSimpleName(), e); } };
        try (var two = Executors.newFixedThreadPool(2)) {
            Callable<String> work = () -> { if (!insideRead) wait.run(); return course.take(insideRead ? wait : () -> {}) ? "신청됨" : "자리 없음"; };
            var told = new ArrayList<String>();
            for (var f : two.invokeAll(List.of(work, work))) { try { told.add(f.get()); } catch (ExecutionException e) { told.add("오류 " + e.getCause().getMessage()); } }
            Collections.sort(told);
            return told;
        }
    }
}
