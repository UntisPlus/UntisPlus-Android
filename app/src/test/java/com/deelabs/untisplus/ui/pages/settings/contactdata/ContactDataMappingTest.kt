package com.deelabs.untisplus.ui.pages.settings.contactdata

import com.deelabs.untisplus.exceptions.UntisRestApiException
import com.deelabs.untisplus.model.rest.ErrorResponse
import com.deelabs.untisplus.model.rest.UserContactData
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ContactDataMappingTest {
	@Test
	fun `toForm maps nullable api fields and flags`() {
		val form = UserContactData(
			email = "a@example.com",
			telephoneNumber = "123",
			mobileNumber = null,
			street = "Main St",
			postCode = "12345",
			city = "Town",
			areContactDetailsWriteable = true,
			userEmailMissingOrDifferentToMasterData = false,
		).toForm()

		assertEquals("a@example.com", form.email)
		assertEquals("123", form.telephoneNumber)
		assertEquals("", form.mobileNumber)
		assertEquals("Main St", form.street)
		assertEquals("12345", form.postCode)
		assertEquals("Town", form.city)
		assertTrue(form.areContactDetailsWriteable)
		assertFalse(form.userEmailMissingOrDifferentToMasterData)
	}

	@Test
	fun `toApiModel trims values and sends blanks as null`() {
		val model = ContactDataForm(
			email = "  a@example.com  ",
			telephoneNumber = " ",
			mobileNumber = "",
			street = "Main St",
			postCode = " 12345 ",
			city = "",
			areContactDetailsWriteable = true,
			userEmailMissingOrDifferentToMasterData = true,
		).toApiModel()

		assertEquals("a@example.com", model.email)
		assertNull(model.telephoneNumber)
		assertNull(model.mobileNumber)
		assertEquals("Main St", model.street)
		assertEquals("12345", model.postCode)
		assertNull(model.city)
	}

	@Test
	fun `toUserMessage prefers untis rest api exception message`() {
		val error = UntisRestApiException(ErrorResponse(errorMessage = "Bad request"))

		assertEquals("Bad request", error.toUserMessage())
	}
}
