/********************************************************************************
 * Copyright (c) 2026 EclipseSource and others.
 *
 * This program and the accompanying materials are made available under the
 * terms of the Eclipse Public License v. 2.0 which is available at
 * https://www.eclipse.org/legal/epl-2.0.
 *
 * This Source Code may also be made available under the following Secondary
 * Licenses when the conditions for such availability set forth in the Eclipse
 * Public License v. 2.0 are satisfied: GNU General Public License, version 2
 * with the GNU Classpath Exception which is available at
 * https://www.gnu.org/software/classpath/license.html.
 *
 * SPDX-License-Identifier: EPL-2.0 OR GPL-2.0 WITH Classpath-exception-2.0
 ********************************************************************************/
package org.eclipse.glsp.server.utils;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

public class HtmlUtilTest {

   @Test
   void escapesMarkupAndQuoteCharacters() {
      assertEquals("&lt;b class=&quot;x&quot;&gt;Tom &amp; Jerry&#39;s&lt;/b&gt;",
         HtmlUtil.escapeHtml("<b class=\"x\">Tom & Jerry's</b>"));
   }

   @Test
   void leavesPlainTextUnchanged() {
      assertEquals("Automated task 1", HtmlUtil.escapeHtml("Automated task 1"));
   }

   @Test
   void rendersNullAsEmptyText() {
      assertEquals("", HtmlUtil.escapeHtml(null));
   }
}
