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
package com.invirgance.convirgance.web.service;

import com.invirgance.convirgance.ConvirganceException;
import com.invirgance.convirgance.test.servlet.TestHttpServletRequest;
import com.invirgance.convirgance.test.servlet.TestHttpServletResponse;
import com.invirgance.convirgance.test.servlet.TestServletContext;
import com.invirgance.convirgance.web.http.HttpRequest;
import com.invirgance.convirgance.web.http.HttpResponse;
import com.invirgance.convirgance.web.parameter.Parameter;
import com.invirgance.convirgance.web.parameter.PathVariable;
import com.invirgance.convirgance.web.parameter.RequestParameter;
import com.invirgance.convirgance.web.servlet.ServiceLoader;
import com.invirgance.convirgance.web.servlet.ServiceState;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests for {@link HypermediaRESTService}, covering method-based verb
 * selection, parameter extraction, page forwarding, service invocation with
 * redirect substitution, and error responses.
 *
 * @author jbanes
 */
public class HypermediaRESTServiceTest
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

    private TestServletContext context;

    @BeforeEach
    public void setUp() throws Exception
    {
        // HttpRequest.call() resolves services through the shared ServiceLoader
        // singleton. Clear the singleton (and its cache) so that each test
        // starts with a fresh loader.
        Field instance = ServiceLoader.class.getDeclaredField("instance");

        instance.setAccessible(true);
        instance.set(null, null);

        ServiceState.release();

        context = new TestServletContext();
        context.setRealPathRoot(webappRoot.toFile());
    }

    private TestHttpServletRequest request(String method, String uri)
    {
        var request = new TestHttpServletRequest();

        request.setServletContext(context);
        request.setMethod(method);
        request.setContextPath("/app");
        request.setRequestURI(uri);

        return request;
    }

    private HypermediaVerb verb(String page, String service, String method, String redirect)
    {
        var verb = new HypermediaVerb();

        verb.setPage(page);
        verb.setService(service);
        verb.setMethod(method);
        verb.setRedirect(redirect);

        return verb;
    }

    private HypermediaRESTService newService()
    {
        return new HypermediaRESTService();
    }

    private Parameter pathVariable(String path)
    {
        var parameter = new PathVariable();

        parameter.setPath(path);

        return parameter;
    }

    private Parameter requestParameter(String name)
    {
        var parameter = new RequestParameter();

        parameter.setName(name);

        return parameter;
    }

    private void execute(HypermediaRESTService service, TestHttpServletRequest servletRequest, TestHttpServletResponse servletResponse)
    {
        service.execute(new HttpRequest(servletRequest), new HttpResponse(servletResponse));
    }

    @Test
    public void testGetForwardsPageWithParameters() throws Exception
    {
        var service = newService();
        var request = request("GET", "/app/view/customers/42");
        var response = new TestHttpServletResponse();
        var dispatcher = new CapturingRequestDispatcher("/WEB-INF/pages/customers.jsp");

        request.setParameter("edit", "1");
        request.setRequestDispatcher("/WEB-INF/pages/customers.jsp", dispatcher);

        service.setParameters(List.of(
            pathVariable("/view/customers/{id}"),
            requestParameter("edit")
        ));
        service.setGET(verb("/WEB-INF/pages/customers.jsp", null, null, null));

        execute(service, request, response);

        assertTrue(dispatcher.forwarded);
        assertEquals("/WEB-INF/pages/customers.jsp", dispatcher.forwardPath);
        assertEquals("42", dispatcher.forwardedRequest.getParameter("id"));
        assertEquals("1", dispatcher.forwardedRequest.getParameter("edit"));
        assertEquals(200, response.getStatus());
        assertNull(response.getHeader("Location"));
    }

    @Test
    public void testGetUsesLowercaseMethod() throws Exception
    {
        var service = newService();
        var request = request("get", "/app/view/customers/42");
        var response = new TestHttpServletResponse();
        var dispatcher = new CapturingRequestDispatcher("/WEB-INF/pages/customers.jsp");

        request.setRequestDispatcher("/WEB-INF/pages/customers.jsp", dispatcher);

        service.setGET(verb("/WEB-INF/pages/customers.jsp", null, null, null));

        execute(service, request, response);

        assertTrue(dispatcher.forwarded);
        assertEquals("/WEB-INF/pages/customers.jsp", dispatcher.forwardPath);
    }

    @Test
    public void testPostCallsServiceAndRedirectsWithResultsAndQueryString() throws Exception
    {
        Files.createDirectories(webappRoot.resolve("api/customers"));
        Files.writeString(webappRoot.resolve("api/customers/42.xml"), SELECT_SERVICE, StandardCharsets.UTF_8);

        var service = newService();
        var request = request("POST", "/app/view/customers/42");
        var response = new TestHttpServletResponse();

        request.setQueryString("tab=details");
        request.setParameter("note", "updated");

        service.setParameters(List.of(pathVariable("/view/customers/{id}")));
        service.setPOST(verb(
            null,
            "/api/customers/{id}",
            "POST",
            "/view/customers/{id}"
        ));

        execute(service, request, response);

        // The select service returns the first customer, whose id (1) replaces
        // the path variable (42) when building the redirect.
        assertEquals(303, response.getStatus());
        assertEquals("/app/view/customers/1?tab=details", response.getHeader("Location"));
        assertNull(ServiceState.get("request"));
    }

    @Test
    public void testPutForwardsPageWhenConfigured() throws Exception
    {
        var service = newService();
        var request = request("PUT", "/app/view/customers/42");
        var response = new TestHttpServletResponse();
        var dispatcher = new CapturingRequestDispatcher("/WEB-INF/pages/updated.jsp");

        request.setRequestDispatcher("/WEB-INF/pages/updated.jsp", dispatcher);

        service.setParameters(List.of(pathVariable("/view/customers/{id}")));
        service.setPUT(verb("/WEB-INF/pages/updated.jsp", null, null, null));

        execute(service, request, response);

        assertTrue(dispatcher.forwarded);
        assertEquals("/WEB-INF/pages/updated.jsp", dispatcher.forwardPath);
        assertEquals("42", dispatcher.forwardedRequest.getParameter("id"));
    }

    @Test
    public void testDeleteRedirectsWithoutServiceOrQueryString() throws Exception
    {
        var service = newService();
        var request = request("DELETE", "/app/view/customers/42");
        var response = new TestHttpServletResponse();

        service.setParameters(List.of(pathVariable("/view/customers/{id}")));
        service.setDELETE(verb(null, null, null, "/view/customers"));

        execute(service, request, response);

        assertEquals(303, response.getStatus());
        assertEquals("/app/view/customers", response.getHeader("Location"));
    }

    @Test
    public void testUnsupportedMethodReturns404()
    {
        var service = newService();
        var request = request("PATCH", "/app/view/customers/42");
        var response = new TestHttpServletResponse();

        service.setGET(verb("/WEB-INF/pages/customers.jsp", null, null, null));

        execute(service, request, response);

        assertEquals(404, response.getStatus());
        assertEquals("Not Found", response.getErrorMessage());
    }

    @Test
    public void testUnconfiguredMethodReturns404()
    {
        var service = newService();
        var request = request("GET", "/app/view/customers");
        var response = new TestHttpServletResponse();

        execute(service, request, response);

        assertEquals(404, response.getStatus());
        assertEquals("Not Found", response.getErrorMessage());
    }

    @Test
    public void testVerbWithoutPageOrRedirectReturns503()
    {
        var service = newService();
        var request = request("GET", "/app/view/customers");
        var response = new TestHttpServletResponse();

        service.setGET(verb(null, null, null, null));

        execute(service, request, response);

        assertEquals(503, response.getStatus());
        assertEquals(
            "Service is not configured with a page or redirect for GET request",
            response.getErrorMessage()
        );
    }

    @Test
    public void testMissingParameterInRedirectThrows()
    {
        var service = newService();
        var request = request("GET", "/app/view/customers");
        var response = new TestHttpServletResponse();

        service.setGET(verb(null, null, null, "/view/customers/{missing}"));

        var failure = assertThrows(ConvirganceException.class, () -> execute(service, request, response));

        assertEquals(
            "Parameter missing has not been configured and cannot be replaced in /view/customers/{missing}",
            failure.getMessage()
        );
    }

    @Test
    public void testUnbalancedBracesInRedirectThrows()
    {
        var service = newService();
        var request = request("GET", "/app/view/customers");
        var response = new TestHttpServletResponse();

        service.setGET(verb(null, null, null, "/view/customers/{id"));

        var failure = assertThrows(ConvirganceException.class, () -> execute(service, request, response));

        assertEquals("Unbalanced curly braces in /view/customers/{id", failure.getMessage());
    }

    private static class CapturingRequestDispatcher implements RequestDispatcher
    {
        private final String forwardPath;
        private boolean forwarded;
        private HttpServletRequest forwardedRequest;

        private CapturingRequestDispatcher(String forwardPath)
        {
            this.forwardPath = forwardPath;
        }

        @Override
        public void forward(ServletRequest request, ServletResponse response) throws ServletException, IOException
        {
            this.forwarded = true;
            this.forwardedRequest = (HttpServletRequest)request;
        }

        @Override
        public void include(ServletRequest request, ServletResponse response) throws ServletException, IOException
        {
            throw new UnsupportedOperationException("include is not expected in these tests");
        }
    }
}
