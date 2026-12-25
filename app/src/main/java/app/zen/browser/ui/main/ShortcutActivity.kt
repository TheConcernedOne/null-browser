/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.main

import android.app.Activity
import android.content.Intent
import android.os.Bundle

/**
 * Target of the launcher shortcuts. Launchers start a shortcut with NEW_TASK and CLEAR_TASK, which would tear down the
 * running browser task (open private tabs, Clear on exit). This stub takes that in its own task and forwards the
 * action to the existing MainActivity (singleTask), then finishes. Not exported: only the launcher's shortcut or this app's widget (a PendingIntent) can start it.
 */
class ShortcutActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Only the known actions are forwarded, and nothing else from the intent.
        val action = intent?.action?.takeIf { shortcutRequest(it, 0) != null }
        if (action != null) startActivity(Intent(this, MainActivity::class.java).setAction(action))
        finish()
    }
}
