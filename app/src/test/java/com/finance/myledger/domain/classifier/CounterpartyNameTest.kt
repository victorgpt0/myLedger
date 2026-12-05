package com.finance.myledger.domain.classifier

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class CounterpartyNameTest {

    @Test
    fun stripsMaskedAndFullPhoneNumbersAndExtraSpaces() {
        assertThat(CounterpartyName.display("Jane  Wanjiku 0700***123")).isEqualTo("Jane Wanjiku")
        assertThat(CounterpartyName.display("JOHN DOE 0712345678")).isEqualTo("JOHN DOE")
        assertThat(CounterpartyName.display("JANE DOE 254722334455")).isEqualTo("JANE DOE")
    }

    @Test
    fun stripsPaybillAccountAndLeadingYear() {
        assertThat(CounterpartyName.display("Stanbic Bank for account 555111")).isEqualTo("Stanbic Bank")
        assertThat(CounterpartyName.display("2026 Safaricom Final Dividend")).isEqualTo("Safaricom Final Dividend")
    }

    @Test
    fun keepsBusinessNamesAndNumbersThatArentPhones() {
        assertThat(CounterpartyName.display("SUNRISE DELIVERY ENTERPRISE.")).isEqualTo("SUNRISE DELIVERY ENTERPRISE")
        assertThat(CounterpartyName.display("NAIVAS TILL 123456")).isEqualTo("NAIVAS TILL 123456")
    }

    @Test
    fun stripsLeadingAgentOrTillNumber() {
        assertThat(CounterpartyName.display("123456 - CORNER SHOP AGENT")).isEqualTo("CORNER SHOP AGENT")
        assertThat(CounterpartyName.display("2003643 - Rossnet ltd Testimony Enterprises Agg"))
            .isEqualTo("Rossnet ltd Testimony Enterprises Agg")
    }

    @Test
    fun keyIgnoresCase() {
        assertThat(CounterpartyName.key("Jane  Wanjiku 0700***123")).isEqualTo(CounterpartyName.key("JANE WANJIKU"))
    }
}
