import Cafe

// region swift
var minute: Int32 = 540
let line = Line(minuteNow: { minute })

line.take(number: 1, menu: "라떼")
minute += 12
line.take(number: 2, menu: "모카")
print("늦은 번호 \(line.late())")
// endregion
