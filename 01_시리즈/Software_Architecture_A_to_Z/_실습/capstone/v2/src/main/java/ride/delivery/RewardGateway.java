package ride.delivery;

import ride.rental.RentalReturned;

/** 반납 소식을 보상에 건네는 길. 같은 프로그램이든 다른 서버든 이 약속은 같아요.
    끝까지 됐으면 돌아오고, 다시 해 볼 만하면 예외, 다시 해도 안 낫는 충돌이면 ConflictingFact를 던져요. */
public interface RewardGateway {
    void send(RentalReturned event);
}
