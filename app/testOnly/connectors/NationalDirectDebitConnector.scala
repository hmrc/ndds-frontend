/*
 * Copyright 2026 HM Revenue & Customs
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package testOnly.connectors

import models.{NddResponse, PrepopulatedJourneyData}
import models.requests.{ChrisSubmissionRequest, GenerateDdiRefRequest, PaymentPlanDuplicateCheckRequest, WorkingDaysOffsetRequest}
import models.responses.*
import play.api.Logging
import play.api.http.Status.{BAD_GATEWAY, OK}
import play.api.libs.json.Json
import play.api.libs.ws.JsonBodyWritables.writeableOf_JsValue
import uk.gov.hmrc.http.client.HttpClientV2
import uk.gov.hmrc.http.{HeaderCarrier, HttpReadsInstances, HttpResponse, StringContextOps, UpstreamErrorResponse}
import uk.gov.hmrc.play.bootstrap.config.ServicesConfig

import javax.inject.{Inject, Singleton}
import scala.concurrent.{ExecutionContext, Future}
import scala.util.Try

@Singleton
class NationalDirectDebitConnector @Inject() (config: ServicesConfig, http: HttpClientV2)(implicit ec: ExecutionContext)
    extends HttpReadsInstances
    with Logging {

  private val nationalDirectDebitBaseUrl: String = config.baseUrl("national-direct-debit") + "/national-direct-debit"

  def prePopulateData(request: PrepopulatedJourneyData)(implicit hc: HeaderCarrier): Future[String] = {
    http
      .post(url"$nationalDirectDebitBaseUrl/journey")
      .withBody(Json.toJson(request))
      .execute[Either[UpstreamErrorResponse, HttpResponse]]
      .flatMap {
        case Left(error) => throw new RuntimeException(s"Failed to pre-populate data: ${error.message}")
        case Right(response) if response.status == OK =>
          Future.fromTry(Try((response.json \ "nextUrl").as[String]))
        case Right(response) =>
          throw new RuntimeException(s"Unexpected status while pre-populating data: ${response.status}")
      }
  }

}
