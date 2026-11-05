// 허락된 자식이 final / sealed / non-sealed 중 하나를 고르지 않으면?
sealed interface Animal permits Dog {}
class Dog implements Animal {}
