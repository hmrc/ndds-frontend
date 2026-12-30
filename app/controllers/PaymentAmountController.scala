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

package controllers

import controllers.actions.*
import forms.PaymentAmountFormProvider
import models.DirectDebitSource.PAYE
import models.{Mode, UserAnswers}
import navigation.Navigator
import pages.{DirectDebitSourcePage, PaymentAmountPage, PrepopulatedJourneyDataPage, TellAboutThisPaymentPage}
import play.api.data.Form
import play.api.i18n.{I18nSupport, MessagesApi}
import play.api.mvc.{Action, AnyContent, MessagesControllerComponents}
import repositories.SessionRepository
import services.NationalDirectDebitService
import uk.gov.hmrc.http.HeaderCarrier
import uk.gov.hmrc.play.bootstrap.frontend.controller.FrontendBaseController
import views.html.PaymentAmountView

import javax.inject.{Inject, Singleton}
import scala.concurrent.{ExecutionContext, Future}

@Singleton
class PaymentAmountController @Inject() (
  override val messagesApi: MessagesApi,
  sessionRepository: SessionRepository,
  navigator: Navigator,
  identify: IdentifierAction,
  getData: DataRetrievalAction,
  requireData: DataRequiredAction,
  formProvider: PaymentAmountFormProvider,
  nationalDirectDebitService: NationalDirectDebitService,
  val controllerComponents: MessagesControllerComponents,
  view: PaymentAmountView
)(implicit ec: ExecutionContext)
    extends FrontendBaseController
    with I18nSupport {

  val form: Form[BigDecimal] = formProvider()

  def onPageLoad(mode: Mode): Action[AnyContent] = (identify andThen getData andThen requireData) { implicit request =>
    val answers = request.userAnswers
    val preparedForm = answers.get(PaymentAmountPage) match {
      case None =>
        answers.get(PrepopulatedJourneyDataPage).fold(form)(prepopulatedData => form.fill(BigDecimal(prepopulatedData.amountInPence) / 100))
      case Some(value) => form.fill(value)
    }
    val selectedAnswers = answers.get(DirectDebitSourcePage)
    val tellAboutPaymentSelected = answers.get(TellAboutThisPaymentPage)
    if (selectedAnswers.contains(PAYE)) {
      if (tellAboutPaymentSelected.contains(false)) {
        Ok(view(preparedForm, mode, routes.TellAboutThisPaymentController.onPageLoad(mode)))
      } else {
        Ok(view(preparedForm, mode, routes.YearEndAndMonthController.onPageLoad(mode)))
      }
    } else {
      Ok(view(preparedForm, mode, routes.PaymentReferenceController.onPageLoad(mode)))
    }
  }

  def onSubmit(mode: Mode): Action[AnyContent] = (identify andThen getData andThen requireData).async { implicit request =>
    val selectedSource = request.userAnswers.get(DirectDebitSourcePage)

    form
      .bindFromRequest()
      .fold(
        formWithErrors =>
          if (selectedSource.contains(PAYE)) {
            Future.successful(BadRequest(view(formWithErrors, mode, routes.YearEndAndMonthController.onPageLoad(mode))))
          } else {
            Future.successful(BadRequest(view(formWithErrors, mode, routes.PaymentReferenceController.onPageLoad(mode))))
          },
        value =>
          for {
            updatedAnswers <- updateAnswers(value, request.userAnswers)
            _              <- sessionRepository.set(updatedAnswers)
          } yield Redirect(navigator.nextPage(PaymentAmountPage, mode, updatedAnswers))
      )
  }

  private def updateAnswers(amount: BigDecimal, userAnswers: UserAnswers)(using HeaderCarrier): Future[UserAnswers] = {
    val newAnswers = Future.fromTry(userAnswers.set(PaymentAmountPage, amount))

    if (userAnswers.get(PrepopulatedJourneyDataPage).exists(p => (BigDecimal(p.amountInPence) / 100) != amount))
      newAnswers.flatMap(nationalDirectDebitService.deletePrepopulatedJourneyData)
    else
      newAnswers
  }
}
