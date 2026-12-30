// region c
#include <stdio.h>
#include "libreceipt_api.h"

int main(void) {
    libreceipt_ExportedSymbols *lib = libreceipt_symbols();

    printf("%d\n", lib->kotlin.root.cafe.total(5000, 2));

    libreceipt_kref_cafe_Receipt receipt =
        lib->kotlin.root.cafe.Receipt.Receipt(7);
    lib->kotlin.root.cafe.Receipt.add(receipt, "라떼", 10000);
    const char *text = lib->kotlin.root.cafe.Receipt.print(receipt);
    printf("%s\n", text);

    lib->DisposeString(text);
    lib->DisposeStablePointer(receipt.pinned);
}
// endregion
