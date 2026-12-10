package com.fahadali.oneos.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OneiosApprovalTokenTest {
    private val code = "0".repeat(64)
    private val token = "oneios-approval-v1\n$code\nrQZDTiAxeLBKc1kFV-axhjDllWVKJTS3hTZMSaKFpstIEInfehFX6LcjLA3z8YnQwgCFKMMrTdTxcxJni0xfAw\n"

    @Test fun signedApprovalOnlyWorksForItsRequestCode() {
        assertEquals(code, OneiosApprovalToken.approvedCode(token, code))
        assertNull(OneiosApprovalToken.approvedCode(token, "1".repeat(64)))
        assertNull(OneiosApprovalToken.approvedCode(token.replace("pstI", "pstJ"), code))
        assertNull(OneiosApprovalToken.approvedCode(token + "extra\n", code))
    }
}
