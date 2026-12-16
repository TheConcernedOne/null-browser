/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.main

import org.junit.Assert.assertEquals
import org.junit.Test

/** The tab avatar letter comes from the site's name, not a language or mobile prefix. */
class AvatarHostTest {
    @Test fun dropsLanguagePrefix() = assertEquals("wikipedia.org", avatarHost("en.wikipedia.org"))
    @Test fun dropsWwwAndMobile() = assertEquals("example.com", avatarHost("www.m.example.com"))
    @Test fun keepsMeaningfulSubdomain() = assertEquals("news.bbc.co.uk", avatarHost("news.bbc.co.uk"))
    @Test fun keepsShortDomain() = assertEquals("x.com", avatarHost("x.com"))
    @Test fun emptyStaysEmpty() = assertEquals("", avatarHost(""))
}
