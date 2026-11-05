// 02-09 실습 — JShell 스크립트로 1장·2장 실험 다시 하기
//   실행: jshell experiments.jsh
//   파일로 실행하면 식의 값이 화면에 자동으로 찍히지 않아요. 그래서 여기서는 println으로 찍어요.
//   (한 줄씩 직접 쳐 볼 때는 println 없이 식만 쳐도 값이 보여요)

// 1) 실수는 근사값이에요 (01-05)
System.out.println("0.1 + 0.2 = " + (0.1 + 0.2));
System.out.println("BigDecimal = " + new BigDecimal("0.1").add(new BigDecimal("0.2")));

// 2) int는 넘치면 음수로 돌아가요 (01-04)
System.out.println("MAX_VALUE + 1 = " + (Integer.MAX_VALUE + 1));

// 3) 글자 수와 length()는 다를 수 있어요 (01-06)
System.out.println("\"자바☕\".length() = " + "자바☕".length());
System.out.println("\"😀\".length() = " + "😀".length() + ", 코드 포인트 수 = " + "😀".codePointCount(0, 2));

// 4) 메서드도 바로 만들어 시험해요
int fib(int n) { return n < 2 ? n : fib(n - 1) + fib(n - 2); }
System.out.println("fib(20) = " + fib(20));

// 5) 지금 쓰는 자바 버전은?
System.out.println("버전 = " + Runtime.version());

// 6) 넘침을 예외로 잡고 싶다면 (예외가 나도 JShell은 죽지 않아요)
Math.addExact(Integer.MAX_VALUE, 1);
System.out.println("예외 다음 줄도 계속 실행돼요");
/exit
