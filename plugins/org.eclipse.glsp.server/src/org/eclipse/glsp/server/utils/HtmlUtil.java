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

public final class HtmlUtil {

   private HtmlUtil() {}

   /**
    * Escapes the given text for use as HTML or XML text content or as a quoted attribute value.
    * Use it whenever untrusted values, such as model data or user input, are embedded into markup strings like the
    * code of a {@link org.eclipse.glsp.graph.GPreRenderedElement}.
    *
    * @param text The text to escape, or {@code null} for empty text.
    * @return The escaped text, or an empty string if {@code text} is {@code null}.
    */
   public static String escapeHtml(final String text) {
      if (text == null) {
         return "";
      }
      StringBuilder escaped = new StringBuilder(text.length());
      for (char character : text.toCharArray()) {
         switch (character) {
            case '&' -> escaped.append("&amp;");
            case '<' -> escaped.append("&lt;");
            case '>' -> escaped.append("&gt;");
            case '"' -> escaped.append("&quot;");
            case '\'' -> escaped.append("&#39;");
            default -> escaped.append(character);
         }
      }
      return escaped.toString();
   }
}
