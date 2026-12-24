# bangeum

지난 시간을 `3분 전`처럼 읽는 말로 바꿔요. 알림이나 채팅처럼 방금 일어난 일을 적는 화면에 어울려요.

## 시작하기

코틀린 2.3과 자바 17부터 써요. 따로 준비할 것은 없어요.

```kts
implementation("com.example.bangeum:bangeum:1.2.0")
```

```kotlin
println(20.seconds.toAgoText())  // 방금 전
println(5.8.hours.toAgoText())   // 5시간 전
```

## 짧게 적기

```kotlin
val badge = AgoFormat { style = AgoStyle.SHORT }
println(3.minutes.toAgoText(badge)) // 3분
```

## 하지 않는 일

앞으로의 일은 적지 않아요. 음수를 넣으면 `IllegalArgumentException`이 나요.
