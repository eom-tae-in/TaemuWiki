package cafe

import kotlin.test.Test
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest
import org.springframework.http.MediaType.TEXT_PLAIN
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get

@WebMvcTest(GreetingController::class)
@EnableConfigurationProperties(CafeProperties::class)
class GreetingControllerTest(private val mvc: MockMvc) {
    // region param
    @Test
    fun theQuestionMarkDecidesWhatIsRequired() {
        mvc.get("/hello").andExpect {
            status { isOk() }
            content { string("동네 카페입니다, 손님") }
        }
        mvc.get("/call").andExpect { status { isBadRequest() } }
    }
    // endregion

    // region plain
    @Test
    fun theGuestsWordsAreNeverHtml() {
        mvc.get("/call?guest={guest}", "<b>돌</b>") {
            header("Accept", "text/html,*/*;q=0.8")   // 브라우저가 보내는 것
        }.andExpect {
            content { contentTypeCompatibleWith(TEXT_PLAIN) }
        }
    }
    // endregion
}
