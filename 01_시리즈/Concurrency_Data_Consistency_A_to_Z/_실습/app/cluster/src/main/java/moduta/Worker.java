package moduta;

/** 임대를 얻고, 오래 계산하고, 결과를 쓰는 작업자 하나. Fencing이 이 프로세스를 멈췄다 깨워요. */
class Worker {
    public static void main(String[] args) throws Exception {
        var leases = new Leases(new Db(args[0])); String name = args[1], how = args[2];
        long token = leases.take(name, 1).orElseThrow();
        System.out.println("받음 " + token);
        Thread.sleep(400);                                          // 오래 걸리는 계산
        String result = name + "의 값"; int rows;
        if (how.equals("check")) {
            // #region check
            if (!leases.mine(token)) { System.out.println("저장 포기"); return; }
            System.out.println("아직 내 임대");                      // 여기서 멈추면?
            Thread.sleep(400);
            rows = leases.saveBlind(result);
            // #endregion
        } else rows = how.equals("fence") ? leases.save(token, result) : leases.saveBlind(result);
        System.out.println("저장 " + rows + "행");
    }
}
