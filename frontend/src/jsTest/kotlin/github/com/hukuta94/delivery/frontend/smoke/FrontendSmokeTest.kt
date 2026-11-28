package github.com.hukuta94.delivery.frontend.smoke

import org.w3c.fetch.RequestInit
import org.w3c.fetch.Response
import kotlin.js.Promise
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

/**
 * Smoke tests of the running UI: nginx serves the page and passes the requests of the API to the app.
 * They run with `smokeTest` against a stand, never with `test`.
 */
class FrontendSmokeTest {

    @Test
    fun `running UI serves the page of the field`(): Promise<*> {
        // Given
        val path = "/"

        // When
        val response = send(
            method = "GET",
            path = path,
        )

        // Then
        return response.then { page ->
            page.text().then { body ->
                assertEquals(200, page.status.toInt())
                assertContains(body, "frontend.js")
            }
        }
    }

    @Test
    fun `running UI passes the requests of the API to the application`(): Promise<*> {
        // Given
        val path = "/api/v1/field/"

        // When
        val response = send(
            method = "GET",
            path = path,
        )

        // Then
        return response.then {
            assertEquals(200, it.status.toInt())
        }
    }

    @Test
    fun `running UI passes the order its button creates to the application`(): Promise<*> {
        // Given
        val path = "/api/v1/orders/"

        // When
        val response = send(
            method = "POST",
            path = path,
        )

        // Then
        return response.then {
            assertEquals(202, it.status.toInt())
        }
    }
}

/**
 * The global `fetch` of Node: the tests run outside of a browser, so there is no `window` to take it from.
 */
private external fun fetch(
    input: String,
    init: RequestInit,
): Promise<Response>

private fun send(
    method: String,
    path: String,
): Promise<Response> = fetch(
    input = "${uiUrl()}$path",
    init = RequestInit(method = method),
)

/**
 * The origin of the running UI, which `smokeTest` passes from `-PuiUrl`.
 * Read at a test run, not at the load of the tests: `test` loads this file too and doesn't set it.
 */
private fun uiUrl(): String = js("process.env.DELIVERY_UI_URL")
    .unsafeCast<String?>()
    ?: error("DELIVERY_UI_URL is not set: run the tests with `./gradlew :frontend:smokeTest`")
