package ch20.door.rental;

//#region translate
class RentalTable implements Rentals {
    private RentalRow row(String id) {
        return new RentalRow(id, "B17",
                java.time.Instant.parse("2026-03-31T14:59:59.999Z"));
    }

    @Override
    public Closed find(String id) {
        var row = row(id);
        // 표의 칸을 약속한 말로 옮기는 곳은 여기뿐이에요
        return new Closed(row.id(), row.bike(), row.returnedAt());
    }
}
//#endregion
