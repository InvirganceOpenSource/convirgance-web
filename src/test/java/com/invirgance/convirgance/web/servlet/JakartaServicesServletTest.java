/*
 * The MIT License
 *
 * Copyright 2026 jbanes.
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in
 * all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN
 * THE SOFTWARE.
 */
package com.invirgance.convirgance.web.servlet;

import com.invirgance.convirgance.ConvirganceException;
import com.invirgance.convirgance.json.JSONArray;
import com.invirgance.convirgance.json.JSONObject;
import com.invirgance.convirgance.test.servlet.TestHttpServletRequest;
import com.invirgance.convirgance.test.servlet.TestHttpServletResponse;
import com.invirgance.convirgance.test.servlet.TestServletContext;
import com.invirgance.convirgance.test.servlet.TestServletConfig;
import jakarta.servlet.ServletException;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests for {@link JakartaServicesServlet}, covering HTTP method gating via
 * the "methods" initialization parameter and request handling through the
 * {@link ServiceLoader}.
 *
 * @author jbanes
 */
public class JakartaServicesServletTest
{
    @TempDir
    Path webappRoot;

    private static final String SELECT_SERVICE = """
        <?xml version="1.0" encoding="UTF-8"?>

        <SelectService>
            <binding>
                <ClasspathInputBinding>
                    <path>/data/customers.json</path>
                    <input>
                        <JSONInput />
                    </input>
                </ClasspathInputBinding>
            </binding>
            <output>
                <JSONOutput />
            </output>
        </SelectService>
        """;

    private static final String BROKEN_SELECT_SERVICE = """
        <?xml version="1.0" encoding="UTF-8"?>

        <SelectService>
            <binding>
                <ClasspathInputBinding>
                    <path>/data/customers.json</path>
                </ClasspathInputBinding>
            </binding>
            <output>
                <JSONOutput />
            </output>
        </SelectService>
        """;

    private TestServletContext context;
    private JakartaServicesServlet servlet;

    @BeforeEach
    public void setUp() throws Exception
    {
        // JakartaServicesServlet captures the shared ServiceLoader singleton at
        // construction time. Clear the singleton (and its cache) so that each
        // test starts with a fresh loader.
        Field instance = ServiceLoader.class.getDeclaredField("instance");

        instance.setAccessible(true);
        instance.set(null, null);

        context = new TestServletContext();
        context.setRealPathRoot(webappRoot.toFile());

        servlet = new JakartaServicesServlet();
        servlet.init(new TestServletConfig(context, "services"));
    }

    private TestHttpServletRequest request(String uri)
    {
        var request = new TestHttpServletRequest();

        request.setServletContext(context);
        request.setRequestURI(uri);

        return request;
    }

    @Test
    public void testInitWithMethodsParameter() throws Exception
    {
        var config = new TestServletConfig(context, "limited");
        config.setInitParameter("methods", "GET,POST");

        var limited = new JakartaServicesServlet();
        limited.init(config);

        var get = new TestHttpServletResponse();
        assertDoesNotThrow(() -> limited.doGet(request("/init-methods-get"), get));
        assertEquals(404, get.getStatus());

        var post = new TestHttpServletResponse();
        assertDoesNotThrow(() -> limited.doPost(request("/init-methods-post"), post));
        assertEquals(404, post.getStatus());

        var put = new TestHttpServletResponse();
        var putFailure = assertThrows(ConvirganceException.class, () -> limited.doPut(request("/init-methods-put"), put));
        assertEquals("PUT requests are not allowed", putFailure.getMessage());

        var delete = new TestHttpServletResponse();
        var deleteFailure = assertThrows(ConvirganceException.class, () -> limited.doDelete(request("/init-methods-delete"), delete));
        assertEquals("DELETE requests are not allowed", deleteFailure.getMessage());
    }

    @Test
    public void testInitRejectsUnknownMethod() throws Exception
    {
        var config = new TestServletConfig(context, "fetching");
        config.setInitParameter("methods", "FETCH");

        var rejecting = new JakartaServicesServlet();

        var failure = assertThrows(ServletException.class, () -> rejecting.init(config));

        assertEquals("Unsupported HTTP method FETCH", failure.getMessage());
    }

    @Test
    public void testInitDefaultsAllowAllMethods() throws Exception
    {
        // setUp() initializes the servlet without any initialization parameters,
        // so all four verbs must pass the gate. The 404 from the missing service
        // proves the request reached handleRequest.
        var get = new TestHttpServletResponse();
        assertDoesNotThrow(() -> servlet.doGet(request("/init-defaults-get"), get));
        assertEquals(404, get.getStatus());

        var post = new TestHttpServletResponse();
        assertDoesNotThrow(() -> servlet.doPost(request("/init-defaults-post"), post));
        assertEquals(404, post.getStatus());

        var put = new TestHttpServletResponse();
        assertDoesNotThrow(() -> servlet.doPut(request("/init-defaults-put"), put));
        assertEquals(404, put.getStatus());

        var delete = new TestHttpServletResponse();
        assertDoesNotThrow(() -> servlet.doDelete(request("/init-defaults-delete"), delete));
        assertEquals(404, delete.getStatus());
    }

    @Test
    public void testHandleRequest404WhenServiceMissing() throws Exception
    {
        var response = new TestHttpServletResponse();

        servlet.handleRequest(request("/missing-service"), response);

        assertEquals(404, response.getStatus());
        assertEquals("Service not found", response.getErrorMessage());
        assertTrue(response.isCommitted());
        assertNull(ServiceState.get("request"));
    }

    @Test
    public void testHandleRequestExecutesService() throws Exception
    {
        Files.writeString(webappRoot.resolve("executes-service.xml"), SELECT_SERVICE, StandardCharsets.UTF_8);

        var response = new TestHttpServletResponse();

        servlet.handleRequest(request("/executes-service"), response);

        assertEquals(200, response.getStatus());
        assertEquals("application/json", response.getContentType());

        var results = new JSONArray<JSONObject>(response.getBodyAsString());

        assertEquals(2, results.size());
        assertEquals("Ada Lovelace", results.get(0).getString("name"));
        assertEquals("78701", results.get(0).getString("zipcode"));
        assertEquals("Grace Hopper", results.get(1).getString("name"));

        assertNull(ServiceState.get("request"));
    }

    @Test
    public void testHandleRequestWrapsServiceFailure() throws Exception
    {
        // The binding has no input configured, so getBinding() fails with a
        // NullPointerException before SelectService touches the response.
        Files.writeString(webappRoot.resolve("broken-service.xml"), BROKEN_SELECT_SERVICE, StandardCharsets.UTF_8);

        var response = new TestHttpServletResponse();

        var failure = assertThrows(ServletException.class, () -> servlet.handleRequest(request("/broken-service"), response));

        assertInstanceOf(NullPointerException.class, failure.getCause());

        // Nothing was written before the failure, so handleRequest reset the
        // response and left it clean.
        assertFalse(response.isCommitted());
        assertEquals(200, response.getStatus());
        assertEquals("", response.getBodyAsString());
        assertNull(response.getContentType());
        assertNull(ServiceState.get("request"));
    }
}