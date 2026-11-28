package github.com.hukuta94.delivery.api.http.field

import com.jayway.jsonpath.JsonPath
import github.com.hukuta94.delivery.core.application.query.common.LocationResponse
import github.com.hukuta94.delivery.core.application.query.field.FieldResponse
import github.com.hukuta94.delivery.core.application.query.field.GetFieldQuery
import io.kotest.assertions.assertSoftly
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import org.springframework.http.HttpStatus
import org.springframework.mock.web.MockHttpServletResponse
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.setup.MockMvcBuilders

internal class FieldControllerV1Test : StringSpec({

    val field = FieldResponse(
        min = LocationResponse(
            x = 1,
            y = 2,
        ),
        max = LocationResponse(
            x = 10,
            y = 20,
        ),
    )
    val fieldQuery = object : GetFieldQuery {
        override fun execute() = field
    }

    val sut = FieldControllerV1(fieldQuery)

    fun FieldControllerV1.showField(): MockHttpServletResponse = MockMvcBuilders
        .standaloneSetup(this)
        .build()
        .get("/api/v1/field/")
        .andReturn()
        .response

    fun MockHttpServletResponse.json(path: String): Int = JsonPath.read(
        getContentAsString(Charsets.UTF_8),
        path,
    )

    "field is shown by its smallest and largest location" {
        // When
        val response = sut.showField()

        // Then
        assertSoftly {
            response.status shouldBe HttpStatus.OK.value()
            response.json("$.min.x") shouldBe 1
            response.json("$.min.y") shouldBe 2
            response.json("$.max.x") shouldBe 10
            response.json("$.max.y") shouldBe 20
        }
    }
})
