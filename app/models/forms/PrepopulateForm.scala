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

package models.forms

import forms.mappings.Mappings
import models.*
import play.api.data.Forms.*
import play.api.data.{Form, Mapping}

case class PrepopulateForm(prepopulateRequest: PrepopulateNddsRequest)

object PrepopulateForm {

  private def toPaymentPlanType(value: String): PaymentPlanType =
    PaymentPlanType.values
      .find(_.toString == value)
      .getOrElse(
        throw new IllegalArgumentException(s"Invalid PaymentPlanType: $value")
      )

  private def toDirectDebitSource(value: String): DirectDebitSource =
    DirectDebitSource.values
      .find(_.toString == value)
      .getOrElse(
        throw new IllegalArgumentException(s"Invalid DirectDebitSource: $value")
      )

  private val unliftPrepopulate: PrepopulateNddsRequest => Option[
    (PaymentPlanType, DirectDebitSource, String, Long, CredId)
  ] = p =>
    Some(
      (p.paymentPlanType, p.directDebitSource, p.paymentReference, p.amountInPence, p.credId)
    )

  def form: Form[PrepopulateNddsRequest] = {
    val prepopulateFormMapping: Mapping[PrepopulateNddsRequest] =
      mapping(
        "paymentPlanType"   -> nonEmptyText.transform[PaymentPlanType](toPaymentPlanType, _.toString),
        "directDebitSource" -> nonEmptyText.transform[DirectDebitSource](toDirectDebitSource, _.toString),
        "paymentReference"  -> nonEmptyText,
        "amountInPence"     -> longNumber(min = 1),
        "credId"            -> nonEmptyText.transform[CredId](CredId.apply, _.value)
      )(PrepopulateNddsRequest.apply)(unliftPrepopulate)

    Form(prepopulateFormMapping)
  }
}
