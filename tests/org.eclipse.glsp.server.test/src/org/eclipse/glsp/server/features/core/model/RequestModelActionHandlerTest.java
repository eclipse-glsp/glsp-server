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

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

import org.eclipse.glsp.server.actions.RecordingActionDispatcher;
import org.eclipse.glsp.server.actions.SaveModelAction;
import org.eclipse.glsp.server.actions.StatusAction;
import org.eclipse.glsp.server.features.progress.ProgressMonitor;
import org.eclipse.glsp.server.model.DefaultGModelState;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

public class RequestModelActionHandlerTest {

   private final RuntimeException loadError = new IllegalStateException("load failed");
   private RecordingActionDispatcher dispatcher;
   private int progressEnded;

   @BeforeEach
   void setUp() {
      dispatcher = new RecordingActionDispatcher();
      progressEnded = 0;
   }

   @Test
   void replacesLoadingStatusWithErrorStatusWhenLoadingFails() {
      RequestModelActionHandler handler = setUpFailingHandler(new RequestModelActionHandler());

      RuntimeException thrown = assertThrows(RuntimeException.class,
         () -> handler.executeAction(new RequestModelAction()));

      assertSame(loadError, thrown);
      assertEquals(List.of("INFO: Model loading in progress", "ERROR: Failed to load the model: load failed"),
         dispatchedStatuses());
      assertEquals(1, progressEnded);
   }

   @Test
   void rethrowsWhenErrorHookIsOverridden() {
      RequestModelActionHandler handler = setUpFailingHandler(new RequestModelActionHandler() {
         @Override
         protected void handleModelLoadingError(final RuntimeException error, final ProgressMonitor monitor) {}
      });

      RuntimeException thrown = assertThrows(RuntimeException.class,
         () -> handler.executeAction(new RequestModelAction()));

      assertSame(loadError, thrown);
      assertEquals(List.of("INFO: Model loading in progress"), dispatchedStatuses());
      assertEquals(0, progressEnded);
   }

   private RequestModelActionHandler setUpFailingHandler(final RequestModelActionHandler handler) {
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
            progressEnded++;
         }
      };
      return handler;
   }

   private List<String> dispatchedStatuses() {
      return dispatcher.getDispatchedActions().stream()
         .filter(StatusAction.class::isInstance)
         .map(StatusAction.class::cast)
         .map(status -> status.getSeverity() + ": " + status.getMessage())
         .collect(Collectors.toList());
   }
}
