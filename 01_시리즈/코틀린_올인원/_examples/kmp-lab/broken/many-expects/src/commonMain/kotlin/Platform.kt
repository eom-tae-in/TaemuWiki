// region expects
expect class AppContext

expect fun toast(context: AppContext, text: String)
expect fun saveDraft(context: AppContext, text: String)
expect fun today(): String
expect fun orderNumber(): String
// endregion
