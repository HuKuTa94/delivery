package github.com.hukuta94.delivery.frontend.smoke

import org.w3c.fetch.RequestInit
import org.w3c.fetch.Response
import kotlin.js.Promise
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

/**
 * Smoke tests of the running UI: nginx serves the page and proxies the API to the app.
 * Run by `smokeTest` against a stand, never by `test`.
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

/** Global `fetch` of Node: no `window` outside a browser. */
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
 * Origin of the running UI, passed by `smokeTest` from `-PuiUrl`.
 * Read per test run, not on load: `test` loads this file too, without it.
 */
private fun uiUrl(): String = js("process.env.DELIVERY_UI_URL")
    .unsafeCast<String?>()
    ?: error("DELIVERY_UI_URL is not set: run the tests with `./gradlew :frontend:smokeTest`")
