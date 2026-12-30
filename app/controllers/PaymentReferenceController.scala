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

import config.FrontendAppConfig
import controllers.actions.*
import forms.PaymentReferenceFormProvider
import models.DirectDebitSource.{MGD, SA, TC}
import models.requests.DataRequest
import models.{DirectDebitSource, Mode, PaymentPlanType, UserAnswers}
import navigation.Navigator
import pages.{CreateConfirmationPage, DirectDebitSourcePage, PaymentPlanTypePage, PaymentReferencePage, PrepopulatedJourneyDataPage}
import play.api.i18n.{I18nSupport, MessagesApi}
import play.api.mvc.{Action, AnyContent, Call, MessagesControllerComponents}
import repositories.SessionRepository
import services.NationalDirectDebitService
import uk.gov.hmrc.http.HeaderCarrier
import uk.gov.hmrc.play.bootstrap.frontend.controller.FrontendBaseController
import validation.ReferenceTypeValidatorMap
import views.html.PaymentReferenceView

import javax.inject.{Inject, Singleton}
import scala.concurrent.{ExecutionContext, Future}

@Singleton
class PaymentReferenceController @Inject() (
  override val messagesApi: MessagesApi,
  sessionRepository: SessionRepository,
  navigator: Navigator,
  identify: IdentifierAction,
  getData: DataRetrievalAction,
  requireData: DataRequiredAction,
  formProvider: PaymentReferenceFormProvider,
  nationalDirectDebitService: NationalDirectDebitService,
  val controllerComponents: MessagesControllerComponents,
  view: PaymentReferenceView,
  appConfig: FrontendAppConfig
)(implicit ec: ExecutionContext)
    extends FrontendBaseController
    with I18nSupport {

  private def backLocation(directDebitSource: Option[DirectDebitSource], mode: Mode): Call =
    if (directDebitSource.contains(MGD) || (directDebitSource.contains(SA) && appConfig.isSaBppEnabled) || directDebitSource.contains(TC)) {
      routes.PaymentPlanTypeController.onPageLoad(mode)
    } else {
      routes.DirectDebitSourceController.onPageLoad(mode)
    }

  // this is the first time we know what the payment plan type is - check if we need to delete prepop data based on plan type
  private def getUserAnswers(using r: DataRequest[?]): Future[UserAnswers] = {
    val userAnswers = r.userAnswers
    val paymentPlanType = userAnswers.get(PaymentPlanTypePage).getOrElse(PaymentPlanType.SinglePaymentPlan)

    if (userAnswers.get(PrepopulatedJourneyDataPage).exists(_.paymentPlanType != paymentPlanType))
      nationalDirectDebitService.deletePrepopulatedJourneyData(userAnswers)
    else
      Future.successful(userAnswers)
  }

  def onPageLoad(mode: Mode): Action[AnyContent] = (identify andThen getData andThen requireData).async { implicit request =>
    getUserAnswers.map { answers =>
      val selectedAnswers = answers.get(DirectDebitSourcePage)
      val dds = selectedAnswers.flatMap(dds => DirectDebitSource.objectMap.get(dds.toString))
      val result = dds.flatMap(v => ReferenceTypeValidatorMap.validatorType(v))

      result match {
        case None =>
          Redirect(navigator.nextPage(PaymentReferencePage, mode, answers))
        case Some(_) =>
          val form = formProvider(selectedAnswers, None)
          val preparedForm = answers.get(PaymentReferencePage) match {
            case None =>
              answers.get(PrepopulatedJourneyDataPage).fold(form)(prepopulatedData => form.fill(prepopulatedData.paymentReference))
            case Some(value) => form.fill(value)
          }
          Ok(view(preparedForm, mode, selectedAnswers, backLocation(selectedAnswers, mode)))
      }
    }
  }

  def onSubmit(mode: Mode): Action[AnyContent] = (identify andThen getData andThen requireData).async { implicit request =>
    val answers = request.userAnswers
    val selectedAnswers = answers.get(DirectDebitSourcePage)
    val confirmed = answers.get(CreateConfirmationPage).contains(true)
    val dds = selectedAnswers.flatMap(dds => DirectDebitSource.objectMap.get(dds.toString))
    val result = dds.flatMap(v => ReferenceTypeValidatorMap.validatorType(v))

    if (confirmed) {
      Future.successful(Redirect(routes.DuplicatePaymentReferenceController.onPageLoad()))
    } else {
      result match {
        case None =>
          Future.successful(Redirect(navigator.nextPage(PaymentReferencePage, mode, answers)))
        case Some(validator) =>
          val form = formProvider(selectedAnswers, Some(validator))
          form
            .bindFromRequest()
            .fold(
              formWithErrors => Future.successful(BadRequest(view(formWithErrors, mode, selectedAnswers, backLocation(selectedAnswers, mode)))),
              value =>
                for {
                  updatedAnswers <- updateAnswers(value, request.userAnswers)
                  _ <-
                    sessionRepository.set(updatedAnswers)
                } yield Redirect(navigator.nextPage(PaymentReferencePage, mode, updatedAnswers))
            )
      }
    }
  }

  private def updateAnswers(reference: String, userAnswers: UserAnswers)(using HeaderCarrier): Future[UserAnswers] = {
    val newAnswers = Future.fromTry(userAnswers.set(PaymentReferencePage, reference))

    if (userAnswers.get(PrepopulatedJourneyDataPage).exists(_.paymentReference != reference))
      newAnswers.flatMap(nationalDirectDebitService.deletePrepopulatedJourneyData)
    else
      newAnswers
  }
}
