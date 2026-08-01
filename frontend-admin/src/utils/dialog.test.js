import { describe, it, expect } from 'vitest'
import { isMessageBoxCancel } from './dialog.js'

describe('dialog utils', () => {
  it('isMessageBoxCancel', () => {
    expect(isMessageBoxCancel('cancel')).toBe(true)
    expect(isMessageBoxCancel('close')).toBe(true)
    expect(isMessageBoxCancel(new Error('cancel'))).toBe(false)
    expect(isMessageBoxCancel(undefined)).toBe(false)
  })
})
