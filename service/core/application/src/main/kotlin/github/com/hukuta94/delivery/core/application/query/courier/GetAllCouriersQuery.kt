package github.com.hukuta94.delivery.core.application.query.courier

import github.com.hukuta94.delivery.core.application.query.Query

/**
 * Every courier, free and busy.
 */
interface GetAllCouriersQuery : Query {
    fun execute(): GetCouriersResponse
}
