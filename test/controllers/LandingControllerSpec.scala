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

import base.SpecBase
import models.{DirectDebitSource, NddResponse, PaymentPlanType, PrepopulatedJourneyData, UserAnswers}
import org.mockito.ArgumentCaptor
import org.mockito.ArgumentMatchers.any
import org.mockito.Mockito.{verify, when}
import org.scalatestplus.mockito.MockitoSugar.mock
import play.api.inject.bind
import play.api.libs.json.{JsObject, Json}
import play.api.test.FakeRequest
import play.api.test.Helpers.*
import repositories.SessionRepository
import services.NationalDirectDebitService
import uk.gov.hmrc.http.HeaderCarrier

import scala.concurrent.Future

class LandingControllerSpec extends SpecBase {

  "Landing Controller" - {
    val mockService = mock[NationalDirectDebitService]

    "must return REDIRECT and the correct view for a GET with no existing debits" in {
      val application = applicationBuilder(userAnswers = None)
        .overrides(
          bind[NationalDirectDebitService].toInstance(mockService)
        )
        .build()

      running(application) {
        when(mockService.retrieveAllDirectDebits(any())(any(), any()))
          .thenReturn(Future.successful(NddResponse(0, Seq())))
        when(mockService.getPrepopulatedJourneyData()(any()))
          .thenReturn(Future.successful(None))

        val request = FakeRequest(GET, routes.LandingController.onPageLoad().url)
        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustBe controllers.routes.SetupDirectDebitPaymentController.onPageLoad().url
      }
    }

    "must return REDIRECT and the correct view for a GET with existing debits" in {
      val application = applicationBuilder(userAnswers = None)
        .overrides(
          bind[NationalDirectDebitService].toInstance(mockService)
        )
        .build()

      running(application) {
        when(mockService.retrieveAllDirectDebits(any())(any(), any()))
          .thenReturn(Future.successful(NddResponse(2, Seq())))
        when(mockService.getPrepopulatedJourneyData()(any()))
          .thenReturn(Future.successful(None))

        val request = FakeRequest(GET, routes.LandingController.onPageLoad().url)
        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustBe controllers.routes.YourDirectDebitInstructionsController.onPageLoad().url
      }
    }

    "must return REDIRECT and the correct view for an unauthenticated user" in {
      val application = applicationBuilder(userAnswers = None)
        .overrides(
          bind[NationalDirectDebitService].toInstance(mockService)
        )
        .build()

      running(application) {
        val request = FakeRequest(GET, routes.LandingController.onPageLoad().url)
        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustBe controllers.routes.YourDirectDebitInstructionsController.onPageLoad().url
      }
    }

    "must store prepopulate journey data if data is found" in {
      val mockSessionRepository = mock[SessionRepository]

      val application = applicationBuilder(userAnswers = None)
        .overrides(
          bind[NationalDirectDebitService].toInstance(mockService),
          bind[SessionRepository].toInstance(mockSessionRepository)
        )
        .build()

      running(application) {
        when(mockService.retrieveAllDirectDebits(any())(any(), any()))
          .thenReturn(Future.successful(NddResponse(0, Seq())))
        when(mockService.getPrepopulatedJourneyData()(any()))
          .thenReturn(Future.successful(Some(dummyPrepopulatedJourneyData)))
        when(mockSessionRepository.set(any())).thenReturn(Future.successful(true))

        val request = FakeRequest(GET, routes.LandingController.onPageLoad().url)
        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustBe controllers.routes.SetupDirectDebitPaymentController.onPageLoad().url

        val captor = ArgumentCaptor.forClass(classOf[UserAnswers])
        verify(mockSessionRepository).set(captor.capture())
        captor.getValue.data mustBe JsObject(Map("prepopulateJourneyData" -> Json.toJson(dummyPrepopulatedJourneyData)))
      }
    }

  }

}
