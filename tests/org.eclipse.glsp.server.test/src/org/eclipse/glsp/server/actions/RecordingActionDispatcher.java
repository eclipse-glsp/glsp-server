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
package org.eclipse.glsp.server.actions;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import org.eclipse.glsp.server.disposable.Disposable;

/** Test {@link ActionDispatcher} that records the dispatched actions instead of handling them. */
public class RecordingActionDispatcher extends Disposable implements ActionDispatcher {
   private final List<Action> dispatchedActions = new ArrayList<>();

   @Override
   public CompletableFuture<Void> dispatch(final Action action) {
      dispatchedActions.add(action);
      return CompletableFuture.completedFuture(null);
   }

   @Override
   public void dispatchAfterNextUpdate(final Action... actions) {}

   public List<Action> getDispatchedActions() { return dispatchedActions; }
}
