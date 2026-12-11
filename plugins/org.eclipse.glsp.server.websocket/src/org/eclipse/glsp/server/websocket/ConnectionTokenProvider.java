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

import java.util.Map;
import java.util.Optional;

/**
 * Opt-in authentication for WebSocket connections: when bound, a client has to pass the token as the
 * {@value GLSPServerEndpoint#CONNECTION_TOKEN_PARAMETER} query parameter of the WebSocket URL, otherwise the
 * {@link GLSPServerEndpoint} closes the connection before any JSON-RPC message is processed. Without a binding, the
 * endpoint takes the token from the {@value #ENVIRONMENT_VARIABLE} environment variable (see
 * {@link #fromEnvironment()}).
 * <p>
 * The token only protects the server if it is random and reaches the legitimate client through a channel others
 * cannot read, e.g. the URL of a page served by the embedding application itself, or the environment of a server
 * process started by the client application. Never pass it as a command line argument, which other users of the
 * machine can read.
 */
@FunctionalInterface
public interface ConnectionTokenProvider {

   /** Environment variable through which the process that starts the server can hand it a connection token. */
   String ENVIRONMENT_VARIABLE = "GLSP_CONNECTION_TOKEN";

   /**
    * Returns the token that clients have to send, or an empty {@link Optional} or a blank token to accept any client.
    *
    * @return the expected connection token
    */
   Optional<String> getConnectionToken();

   /**
    * Creates a provider for the token in the {@value #ENVIRONMENT_VARIABLE} environment variable of this process. An
    * unset or blank variable accepts any client.
    *
    * @return the provider for the token of this process
    */
   static ConnectionTokenProvider fromEnvironment() {
      return fromEnvironment(System.getenv());
   }

   /**
    * Creates a provider for the token in the {@value #ENVIRONMENT_VARIABLE} entry of the given environment. An unset or
    * blank entry accepts any client.
    *
    * @param environment the environment variables to read the token from
    * @return the provider for the token in the given environment
    */
   static ConnectionTokenProvider fromEnvironment(final Map<String, String> environment) {
      Optional<String> token = Optional.ofNullable(environment.get(ENVIRONMENT_VARIABLE))
         .filter(value -> !value.isBlank());
      return () -> token;
   }
}
