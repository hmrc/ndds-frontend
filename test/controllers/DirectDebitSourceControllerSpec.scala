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
import forms.DirectDebitSourceFormProvider
import models.{DirectDebitSource, NddDetails, NormalMode, UserAnswers}
import navigation.{FakeNavigator, Navigator}
import org.mockito.ArgumentCaptor
import org.mockito.ArgumentMatchers.any
import org.mockito.Mockito.{description, never, verify, when}
import org.scalatestplus.mockito.MockitoSugar
import pages.{CreateConfirmationPage, DirectDebitSourcePage, PrepopulatedJourneyDataPage}
import play.api.inject.bind
import play.api.mvc.Call
import play.api.test.FakeRequest
import play.api.test.Helpers.*
import queries.ExistingDirectDebitIdentifierQuery
import repositories.SessionRepository
import services.NationalDirectDebitService
import views.html.DirectDebitSourceView

import java.time.LocalDateTime
import scala.concurrent.Future

class DirectDebitSourceControllerSpec extends SpecBase with MockitoSugar {

  def onwardRoute = Call("GET", "/foo")

  lazy val directDebitSourceRoute = routes.DirectDebitSourceController.onPageLoad(NormalMode).url
  lazy val ConfirmAuthorityRoute = routes.ConfirmAuthorityController.onPageLoad(NormalMode).url
  lazy val bankDetailsAnswerRoute = routes.BankDetailsCheckYourAnswerController.onPageLoad(NormalMode).url
  lazy val directDebitRoute = routes.DirectDebitSummaryController.onPageLoad().url

  val formProvider = new DirectDebitSourceFormProvider()
  val form = formProvider()

  "DirectDebitSource Controller" - {

    "must return OK and the correct view for a GET" in {

      val application = applicationBuilder(userAnswers = Some(emptyUserAnswers)).build()

      running(application) {
        val request = FakeRequest(GET, directDebitSourceRoute)

        val result = route(application, request).value

        val view = application.injector.instanceOf[DirectDebitSourceView]

        status(result) mustEqual OK
        contentAsString(result) mustEqual view(form, NormalMode, Call("GET", ConfirmAuthorityRoute))(request, messages(application)).toString
      }
    }

    "must populate the view correctly on a GET when the question has previously been answered" in {

      val userAnswers = UserAnswers(userAnswersId).set(DirectDebitSourcePage, DirectDebitSource.values.head).success.value

      val application = applicationBuilder(userAnswers = Some(userAnswers)).build()

      running(application) {
        val request = FakeRequest(GET, directDebitSourceRoute)

        val view = application.injector.instanceOf[DirectDebitSourceView]

        val result = route(application, request).value

        status(result) mustEqual OK
        contentAsString(result) mustEqual view(form.fill(DirectDebitSource.values.head), NormalMode, Call("GET", ConfirmAuthorityRoute))(
          request,
          messages(application)
        ).toString
      }
    }

    "must populate the view correctly on a GET when there is prepopulated journey data and the question " +
      "has not previously been answered" in {
        val userAnswers = UserAnswers(userAnswersId).set(PrepopulatedJourneyDataPage, dummyPrepopulatedJourneyData).success.value

        val application = applicationBuilder(userAnswers = Some(userAnswers)).build()

        running(application) {
          val request = FakeRequest(GET, directDebitSourceRoute)

          val view = application.injector.instanceOf[DirectDebitSourceView]

          val result = route(application, request).value

          status(result) mustEqual OK
          contentAsString(result) mustEqual view(form.fill(dummyPrepopulatedJourneyData.directDebitSource),
                                                 NormalMode,
                                                 Call("GET", ConfirmAuthorityRoute)
                                                )(
            request,
            messages(application)
          ).toString
        }
      }

    "must redirect to the next page when valid data is submitted" in {

      val mockSessionRepository = mock[SessionRepository]

      when(mockSessionRepository.set(any())) thenReturn Future.successful(true)

      val application =
        applicationBuilder(userAnswers = Some(emptyUserAnswers))
          .overrides(
            bind[Navigator].toInstance(new FakeNavigator(onwardRoute)),
            bind[SessionRepository].toInstance(mockSessionRepository)
          )
          .build()

      running(application) {
        val request =
          FakeRequest(POST, directDebitSourceRoute)
            .withFormUrlEncodedBody(("value", DirectDebitSource.values.head.toString))

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual onwardRoute.url
      }
    }

    "must clear CreateConfirmationPage when switching to a different source" in {

      val mockSessionRepository = mock[SessionRepository]

      when(mockSessionRepository.set(any())) thenReturn Future.successful(true)

      val userAnswersWithConfirmation = UserAnswers(userAnswersId)
        .set(DirectDebitSourcePage, DirectDebitSource.CT)
        .success
        .value
        .set(CreateConfirmationPage, true)
        .success
        .value

      val application =
        applicationBuilder(userAnswers = Some(userAnswersWithConfirmation))
          .overrides(
            bind[Navigator].toInstance(new FakeNavigator(onwardRoute)),
            bind[SessionRepository].toInstance(mockSessionRepository)
          )
          .build()

      running(application) {
        val request =
          FakeRequest(POST, directDebitSourceRoute)
            .withFormUrlEncodedBody(("value", DirectDebitSource.SA.toString))

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER

        val captor: ArgumentCaptor[UserAnswers] = ArgumentCaptor.forClass(classOf[UserAnswers])
        verify(mockSessionRepository).set(captor.capture())

        val savedAnswers = captor.getValue
        savedAnswers.get(CreateConfirmationPage) mustBe None
        savedAnswers.get(DirectDebitSourcePage) mustBe Some(DirectDebitSource.SA)
      }
    }

    "must clear CreateConfirmationPage when selecting the same source again" in {

      val mockSessionRepository = mock[SessionRepository]

      when(mockSessionRepository.set(any())) thenReturn Future.successful(true)

      val userAnswersWithConfirmation = UserAnswers(userAnswersId)
        .set(DirectDebitSourcePage, DirectDebitSource.SA)
        .success
        .value
        .set(CreateConfirmationPage, true)
        .success
        .value

      val application =
        applicationBuilder(userAnswers = Some(userAnswersWithConfirmation))
          .overrides(
            bind[Navigator].toInstance(new FakeNavigator(onwardRoute)),
            bind[SessionRepository].toInstance(mockSessionRepository)
          )
          .build()

      running(application) {
        val request =
          FakeRequest(POST, directDebitSourceRoute)
            .withFormUrlEncodedBody(("value", DirectDebitSource.SA.toString))

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER

        val captor: ArgumentCaptor[UserAnswers] = ArgumentCaptor.forClass(classOf[UserAnswers])
        verify(mockSessionRepository).set(captor.capture())

        val savedAnswers = captor.getValue
        savedAnswers.get(CreateConfirmationPage) mustBe None
        savedAnswers.get(DirectDebitSourcePage) mustBe Some(DirectDebitSource.SA)
      }
    }

    Seq(
      (true, ""),
      (false, "not ")
    ).foreach { (isDifferent, description) =>
      s"must ${description}clear prepopulate journey data if ${description}selecting a different source" in {
        val mockSessionRepository = mock[SessionRepository]
        val mockService = mock[NationalDirectDebitService]

        val userAnswersWithPrepopulateData = UserAnswers(userAnswersId)
          .set(
            PrepopulatedJourneyDataPage,
            dummyPrepopulatedJourneyData.copy(directDebitSource = DirectDebitSource.SDLT)
          )
          .success
          .value

        val application =
          applicationBuilder(userAnswers = Some(userAnswersWithPrepopulateData))
            .overrides(
              bind[Navigator].toInstance(new FakeNavigator(onwardRoute)),
              bind[SessionRepository].toInstance(mockSessionRepository),
              bind[NationalDirectDebitService].toInstance(mockService)
            )
            .build()

        running(application) {
          when(mockService.deletePrepopulatedJourneyData(any())(any())) thenReturn Future.successful(emptyUserAnswers)
          when(mockSessionRepository.set(any())) thenReturn Future.successful(true)

          val source = if (isDifferent) DirectDebitSource.CT else DirectDebitSource.SDLT
          val request =
            FakeRequest(POST, directDebitSourceRoute)
              .withFormUrlEncodedBody(("value", source.toString))

          val result = route(application, request).value

          status(result) mustEqual SEE_OTHER

          if (isDifferent)
            verify(mockService).deletePrepopulatedJourneyData(any())(any())
          else
            verify(mockService, never).deletePrepopulatedJourneyData(any())(any())
        }
      }
    }

    "must return a Bad Request and errors when invalid data is submitted" in {

      val application = applicationBuilder(userAnswers = Some(emptyUserAnswers)).build()

      running(application) {
        val request =
          FakeRequest(POST, directDebitSourceRoute)
            .withFormUrlEncodedBody(("value", "invalid value"))

        val boundForm = form.bind(Map("value" -> "invalid value"))

        val view = application.injector.instanceOf[DirectDebitSourceView]

        val result = route(application, request).value

        status(result) mustEqual BAD_REQUEST
        contentAsString(result) mustEqual view(boundForm, NormalMode, Call("GET", ConfirmAuthorityRoute))(request, messages(application)).toString
      }
    }

    "redirect to System Error for a GET if no existing data is found" in {

      val application = applicationBuilder(userAnswers = None).build()

      running(application) {
        val request = FakeRequest(GET, directDebitSourceRoute)

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual routes.SystemErrorController.onPageLoad().url
      }
    }

    "redirect to System Error for a POST if no existing data is found" in {

      val application = applicationBuilder(userAnswers = None).build()

      running(application) {
        val request =
          FakeRequest(POST, directDebitSourceRoute)
            .withFormUrlEncodedBody(("value", DirectDebitSource.values.head.toString))

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual routes.SystemErrorController.onPageLoad().url
      }
    }

    "must start setting up a new payment plan from the Direct Debit page" - {

      "must return OK and the correct view for a GET" in {

        val userAnswersWithDirectDebitReference =
          emptyUserAnswers
            .set(
              ExistingDirectDebitIdentifierQuery,
              NddDetails("directDebitReference",
                         LocalDateTime.now(),
                         "bankSortCode",
                         "bankAccountNumber",
                         "bankAccountName",
                         auDdisFlag       = true,
                         numberOfPayPlans = 2
                        )
            )
            .success
            .value

        val application = applicationBuilder(userAnswers = Some(userAnswersWithDirectDebitReference)).build()

        running(application) {
          val request = FakeRequest(GET, directDebitSourceRoute)

          val result = route(application, request).value

          val view = application.injector.instanceOf[DirectDebitSourceView]

          status(result) mustEqual OK
          contentAsString(result) mustEqual view(form, NormalMode, Call("GET", directDebitRoute))(request, messages(application)).toString
        }
      }

      "must return a Bad Request and errors when invalid data is submitted" in {

        val userAnswersWithDirectDebitReference =
          emptyUserAnswers
            .set(
              ExistingDirectDebitIdentifierQuery,
              NddDetails("directDebitReference",
                         LocalDateTime.now(),
                         "bankSortCode",
                         "bankAccountNumber",
                         "bankAccountName",
                         auDdisFlag       = true,
                         numberOfPayPlans = 2
                        )
            )
            .success
            .value

        val application = applicationBuilder(userAnswers = Some(userAnswersWithDirectDebitReference)).build()

        running(application) {
          val request =
            FakeRequest(POST, directDebitSourceRoute)
              .withFormUrlEncodedBody(("value", "invalid value"))

          val boundForm = form.bind(Map("value" -> "invalid value"))

          val view = application.injector.instanceOf[DirectDebitSourceView]

          val result = route(application, request).value

          status(result) mustEqual BAD_REQUEST
          contentAsString(result) mustEqual view(boundForm, NormalMode, Call("GET", directDebitRoute))(request, messages(application)).toString
        }
      }
    }
  }
}
