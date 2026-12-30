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

import cats.syntax.traverse.*
import controllers.actions.IdentifierAction
import models.{PrepopulatedJourneyData, UserAnswers}
import models.requests.IdentifierRequest
import pages.PrepopulatedJourneyDataPage
import play.api.Logging
import play.api.i18n.I18nSupport
import play.api.mvc.{Action, AnyContent, MessagesControllerComponents}
import repositories.SessionRepository
import services.NationalDirectDebitService
import uk.gov.hmrc.play.bootstrap.frontend.controller.FrontendBaseController

import javax.inject.{Inject, Singleton}
import scala.concurrent.{ExecutionContext, Future}

@Singleton
class LandingController @Inject() (nddService: NationalDirectDebitService,
                                   sessionRepository: SessionRepository,
                                   val controllerComponents: MessagesControllerComponents,
                                   identify: IdentifierAction
                                  )(implicit ec: ExecutionContext)
    extends FrontendBaseController
    with I18nSupport
    with Logging {

  def onPageLoad(): Action[AnyContent] = identify.async { implicit request =>
    for {
      rdsResponse     <- nddService.retrieveAllDirectDebits(request.userId)
      prepopulateData <- nddService.getPrepopulatedJourneyData()
      _               <- prepopulateData.map(storePrepopulateData).sequence
    } yield {
      if (rdsResponse.directDebitCount == 0) {
        Redirect(routes.SetupDirectDebitPaymentController.onPageLoad())
      } else {
        Redirect(routes.YourDirectDebitInstructionsController.onPageLoad())
      }
    }
  }

  private def storePrepopulateData(prepopulateJourneyData: PrepopulatedJourneyData)(using r: IdentifierRequest[?]) = {
    val userAnswers = UserAnswers(r.userId).setOrException(PrepopulatedJourneyDataPage, prepopulateJourneyData)
    sessionRepository.set(userAnswers)
  }

}
