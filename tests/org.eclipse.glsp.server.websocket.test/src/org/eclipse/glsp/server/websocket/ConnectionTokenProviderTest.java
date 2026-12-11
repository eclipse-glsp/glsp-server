/*******************************************************************************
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
 ******************************************************************************/
package org.eclipse.glsp.server.websocket;

import static org.eclipse.glsp.server.websocket.ConnectionTokenProvider.ENVIRONMENT_VARIABLE;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

public class ConnectionTokenProviderTest {

   @Test
   void environmentTokenIsUsed() {
      ConnectionTokenProvider provider = ConnectionTokenProvider.fromEnvironment(Map.of(ENVIRONMENT_VARIABLE, "abc"));
      assertEquals(Optional.of("abc"), provider.getConnectionToken());
   }

   @Test
   void missingEnvironmentTokenAcceptsAnyClient() {
      assertEquals(Optional.empty(), ConnectionTokenProvider.fromEnvironment(Map.of()).getConnectionToken());
   }

   @ParameterizedTest
   @ValueSource(strings = { "", " " })
   void blankEnvironmentTokenAcceptsAnyClient(final String value) {
      ConnectionTokenProvider provider = ConnectionTokenProvider.fromEnvironment(Map.of(ENVIRONMENT_VARIABLE, value));
      assertEquals(Optional.empty(), provider.getConnectionToken());
   }
}
