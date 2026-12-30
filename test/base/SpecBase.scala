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

package base

import controllers.actions.*
import models.{DirectDebitSource, PaymentPlanType, PrepopulatedJourneyData, UserAnswers}
import models.responses.{DirectDebitDetails, PaymentPlanDetails, PaymentPlanResponse}
import org.scalatest.concurrent.{IntegrationPatience, ScalaFutures}
import org.scalatest.freespec.AnyFreeSpec
import org.scalatest.matchers.must.Matchers
import org.scalatest.{BeforeAndAfterEach, OptionValues, TryValues}
import play.api.Application
import play.api.i18n.{Messages, MessagesApi}
import play.api.inject.bind
import play.api.inject.guice.GuiceApplicationBuilder
import play.api.test.FakeRequest

import java.time.{LocalDate, LocalDateTime}

trait SpecBase extends AnyFreeSpec, Matchers, TryValues, OptionValues, ScalaFutures, IntegrationPatience, BeforeAndAfterEach {

  val userAnswersId: String = "id"

  val LockExpirySessionKey = "lockoutExpiryDateTime"

  private val now = LocalDateTime.now()

  private val currentDate = LocalDate.now()

  val dummyPlanDetailResponse: PaymentPlanResponse =
    PaymentPlanResponse(
      directDebitDetails = DirectDebitDetails(
        bankSortCode       = Some("123456"),
        bankAccountNumber  = Some("12345678"),
        bankAccountName    = Some("John Doe"),
        auDdisFlag         = true,
        submissionDateTime = now.minusDays(5)
      ),
      paymentPlanDetails = PaymentPlanDetails(
        hodService                = "sa",
        planType                  = "dummyPlan",
        paymentReference          = "paymentReference",
        submissionDateTime        = now.minusDays(5),
        scheduledPaymentAmount    = Some(120.00),
        scheduledPaymentStartDate = Some(currentDate.plusDays(5)),
        initialPaymentStartDate   = Some(currentDate),
        initialPaymentAmount      = Some(BigDecimal(25.00)),
        scheduledPaymentEndDate   = Some(currentDate.plusMonths(6)),
        scheduledPaymentFrequency = Some("Monthly"),
        suspensionStartDate       = None,
        suspensionEndDate         = None,
        balancingPaymentAmount    = Some(60.00),
        balancingPaymentDate      = Some(currentDate.plusMonths(6).plusDays(10)),
        totalLiability            = None,
        paymentPlanEditable       = true
      )
    )

  val dummyPrepopulatedJourneyData = PrepopulatedJourneyData(
    PaymentPlanType.SinglePaymentPlan,
    DirectDebitSource.CT,
    "ref",
    123L
  )

  def emptyUserAnswers: UserAnswers = UserAnswers(userAnswersId)

  def messages(app: Application): Messages = app.injector.instanceOf[MessagesApi].preferred(FakeRequest())

  protected def applicationBuilder(userAnswers: Option[UserAnswers] = None, additionalConfig: Map[String, Any] = Map.empty): GuiceApplicationBuilder =
    new GuiceApplicationBuilder()
      .overrides(
        bind[DataRequiredAction].to[DataRequiredActionImpl],
        bind[IdentifierAction].to[FakeIdentifierAction],
        bind[DataRetrievalAction].toInstance(new FakeDataRetrievalAction(userAnswers))
      )
      .configure(additionalConfig)
}
