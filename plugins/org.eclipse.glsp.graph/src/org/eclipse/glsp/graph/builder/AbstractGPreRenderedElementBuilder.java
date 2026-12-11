/********************************************************************************
 * Copyright (c) 2019-2026 EclipseSource and others.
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
package org.eclipse.glsp.graph.builder;

import org.eclipse.glsp.graph.GPreRenderedElement;

public abstract class AbstractGPreRenderedElementBuilder<T extends GPreRenderedElement, E extends AbstractGPreRenderedElementBuilder<T, E>>
   extends GModelElementBuilder<T, E> {
   protected String code;

   public AbstractGPreRenderedElementBuilder(String type) {
      super(type);
   }

   /**
    * Sets the HTML or SVG code of the element. The client renders it as trusted markup, including attributes such as
    * event handlers, so escape every untrusted value (model data, user input) embedded into it.
    *
    * @param code The markup to render.
    * @return This builder.
    */
   public E code(String code) {
      this.code = code;
      return self();
   }

   @Override
   protected void setProperties(T preRendered) {
      super.setProperties(preRendered);
      preRendered.setCode(code);
   }

}
