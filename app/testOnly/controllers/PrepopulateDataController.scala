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

package testOnly.controllers

import config.FrontendAppConfig
import connectors.NationalDirectDebitConnector
import models.PrepopulateNddsRequest
import play.api.i18n.{I18nSupport, MessagesApi}
import play.api.mvc.{Action, AnyContent, MessagesControllerComponents}
import testOnly.views.html.PrepopulateDataPage
import uk.gov.hmrc.play.bootstrap.frontend.controller.FrontendBaseController

import javax.inject.{Inject, Singleton}
import scala.concurrent.ExecutionContext

@Singleton
class PrepopulateDataController @Inject() (
  prepopulatedDataPage: PrepopulateDataPage,
  val controllerComponents: MessagesControllerComponents,
  override val messagesApi: MessagesApi,
  connector: NationalDirectDebitConnector
)(using ExecutionContext, FrontendAppConfig)
    extends FrontendBaseController
    with I18nSupport {

  private val prepopulateForm: Form[PrepopulateNddsRequest] = Form(
    mapping(
      "paymentPlanType"   -> nonEmptyText.transform[PaymentPlanType](PaymentPlanType.apply, _.toString),
      "directDebitSource" -> nonEmptyText.transform[DirectDebitSource](DirectDebitSource.apply, _.toString),
      "paymentReference"  -> nonEmptyText,
      "amountInPence"     -> longNumber(min = 1),
      "credId"            -> nonEmptyText.transform[CredId](CredId.apply, _.value)
    )(PrepopulateNddsRequest.apply)(PrepopulateNddsRequest.unapply)
  )

  val onPageLoad: Action[AnyContent] = Action { implicit request =>
    Ok(prepopulatedDataPage())
  }

  def submitPrepopulateData(requestBody: PrepopulateNddsRequest) = Action { implicit request =>
    val redirectUrl = connector.prePopulateData(requestBody)
  }

}
