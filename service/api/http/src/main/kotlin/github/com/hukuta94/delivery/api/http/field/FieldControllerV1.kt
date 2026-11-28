package github.com.hukuta94.delivery.api.http.field

import github.com.hukuta94.delivery.core.application.query.field.FieldResponse
import github.com.hukuta94.delivery.core.application.query.field.GetFieldQuery
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/v1")
class FieldControllerV1(private val getFieldQuery: GetFieldQuery) {

    @GetMapping("field/")
    fun getField(): ResponseEntity<FieldResponse> = ResponseEntity.ok(getFieldQuery.execute())
}
