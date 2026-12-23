package com.example

import com.example.math.MathEvaluator
import org.junit.Assert.*
import org.junit.Test

class ExampleUnitTest {
  @Test
  fun addition_isCorrect() {
    assertEquals(4, 2 + 2)
  }

  @Test
  fun testBengaliMathEvaluation() {
    val res1 = MathEvaluator.tryEvaluate("২৫০ এর ১৫%")
    assertNotNull(res1)
    assertEquals(37.5, res1!!.result, 0.01)

    val res2 = MathEvaluator.tryEvaluate("১২৫০ + ৪৫০ - ১০০")
    assertNotNull(res2)
    assertEquals(1600.0, res2!!.result, 0.01)

    val res3 = MathEvaluator.tryEvaluate("500 * 2")
    assertNotNull(res3)
    assertEquals(1000.0, res3!!.result, 0.01)
  }
}

