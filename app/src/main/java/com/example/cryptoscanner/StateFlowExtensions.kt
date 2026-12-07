package com.example.cryptoscanner

import kotlinx.coroutines.flow.StateFlow

/**
 * Returns the latest value currently held by this StateFlow.
 *
 * StateFlow exposes its current value through [value]; it is not a Collection
 * or Sequence, so Collection's [first] function is not applicable to it.
 */
fun <T> StateFlow<T>.first(): T = value
