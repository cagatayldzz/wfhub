package com.wfhub.cagatayldzz.billing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GoldLedgerTest {
  @Test
  fun aPurchaseCountsOnce() {
    val ledger = GoldLedger().credit(200, "a").credit(200, "a")
    assertEquals(200, ledger.balance)
  }

  @Test
  fun anIconIsPaidOnce() {
    val ledger = GoldLedger().credit(550, "a").unlock("Tau")!!.unlock("Tau")!!
    assertEquals(350, ledger.balance)
    assertTrue(ledger.owns("Tau"))
  }

  @Test
  fun notEnoughGoldUnlocksNothing() {
    assertNull(GoldLedger().unlock("Void"))
  }

  @Test
  fun theUsualIconIsFree() {
    assertEquals(GoldLedger(), GoldLedger().unlock("Default"))
  }
}
