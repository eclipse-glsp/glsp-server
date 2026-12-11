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
package org.eclipse.glsp.server.features.core.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

import org.eclipse.glsp.server.actions.Action;
import org.eclipse.glsp.server.actions.ActionDispatcher;
import org.eclipse.glsp.server.actions.SaveModelAction;
import org.eclipse.glsp.server.actions.StatusAction;
import org.eclipse.glsp.server.disposable.Disposable;
import org.eclipse.glsp.server.features.progress.ProgressMonitor;
import org.eclipse.glsp.server.model.DefaultGModelState;
import org.junit.jupiter.api.Test;

public class RequestModelActionHandlerTest {

   @Test
   void replacesLoadingStatusWithErrorStatusWhenLoadingFails() {
      RuntimeException loadError = new IllegalStateException("load failed");
      RecordingActionDispatcher dispatcher = new RecordingActionDispatcher();
      int[] progressEnded = { 0 };

      RequestModelActionHandler handler = new RequestModelActionHandler();
      handler.modelState = new DefaultGModelState();
      handler.actionDispatcher = dispatcher;
      handler.sourceModelWatcher = Optional.empty();
      handler.sourceModelStorage = new SourceModelStorage() {
         @Override
         public void loadSourceModel(final RequestModelAction action) {
            throw loadError;
         }

         @Override
         public void saveSourceModel(final SaveModelAction action) {}
      };
      handler.progressService = (title, message, percentage) -> new ProgressMonitor() {
         @Override
         public void update(final String updateMessage, final int updatePercentage) {}

         @Override
         public void end() {
            progressEnded[0]++;
         }
      };

      RuntimeException thrown = assertThrows(RuntimeException.class,
         () -> handler.executeAction(new RequestModelAction()));

      assertSame(loadError, thrown);
      List<String> statuses = dispatcher.dispatched.stream()
         .filter(StatusAction.class::isInstance)
         .map(StatusAction.class::cast)
         .map(status -> status.getSeverity() + ": " + status.getMessage())
         .collect(Collectors.toList());
      assertEquals(List.of("INFO: Model loading in progress", "ERROR: Failed to load the model: load failed"),
         statuses);
      assertEquals(1, progressEnded[0]);
   }

   static class RecordingActionDispatcher extends Disposable implements ActionDispatcher {
      private final List<Action> dispatched = new ArrayList<>();

      @Override
      public CompletableFuture<Void> dispatch(final Action action) {
         dispatched.add(action);
         return CompletableFuture.completedFuture(null);
      }

      @Override
      public void dispatchAfterNextUpdate(final Action... actions) {}
   }
}
