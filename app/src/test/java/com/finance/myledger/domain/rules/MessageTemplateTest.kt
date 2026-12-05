package com.finance.myledger.domain.rules

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class MessageTemplateTest {

    @Test
    fun blankedMessage_matchesSameShapeWithDifferentNamesAndAmounts() {
        val original = "ABC12DEF34 Confirmed. Ksh300.00 received from Pochi la Biashara 0712345678 " +
            "on 3/8/26 at 5:00 PM. New M-PESA balance is Ksh1,250.00."
        val pattern = MessageTemplate.build(original, "Pochi la Biashara 0712345678")

        assertThat(MessageTemplate.matches(pattern, original)).isTrue()
        assertThat(
            MessageTemplate.matches(
                pattern,
                "XYZ98AA765 Confirmed. Ksh900.50 received from John Doe 0722000000 " +
                    "on 4/9/26 at 8:15 AM. New M-PESA balance is Ksh2,000.00."
            )
        ).isTrue()
        assertThat(MessageTemplate.matches(pattern, "Your OTP is 123456. Do not share.")).isFalse()
    }
}
