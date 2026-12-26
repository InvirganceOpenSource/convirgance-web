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
import com.invirgance.convirgance.json.JSONObject;
import com.invirgance.convirgance.web.http.HttpRequest;
import com.invirgance.convirgance.web.http.HttpResponse;
import com.invirgance.convirgance.web.parameter.Parameter;
import com.invirgance.convirgance.wiring.annotation.Wiring;
import java.util.Iterator;
import java.util.List;

/**
 * A hypermedia service that selects its {@link HypermediaVerb} configuration
 * by HTTP method rather than by a verb in the URL path. Each of GET, POST, PUT,
 * and DELETE can be configured with its own page, backing service, HTTP method
 * override, and redirect path.<br>
 * <br>
 * When a request is received, the service selects the verb matching the
 * request's HTTP method (case-insensitive). Any {@link Parameter}s configured
 * on this service are evaluated against the request and collected into a
 * single parameter map. If the verb specifies a {@link HypermediaVerb#getService()
 * service} path, placeholder values such as <code>{id}</code> are replaced from
 * the collected parameters and the service is called using the request's
 * parameters as input data and the verb's {@link HypermediaVerb#getMethod()
 * method}. The first record returned by the service, if any, is merged into
 * the collected parameters.<br>
 * <br>
 * After the optional service call, a configured {@link HypermediaVerb#getRedirect()
 * redirect} takes precedence: its placeholders are replaced from the collected
 * parameters, the request's context path is prepended, the original query
 * string is appended when present, and a 303 See Other response is sent with
 * the resulting <code>Location</code> header. Otherwise, if a {@link
 * HypermediaVerb#getPage() page} is configured, processing is forwarded to that
 * page with the collected parameters exposed as request parameters.<br>
 * <br>
 * A request using a method not configured on this service results in a 404 Not
 * Found response. A configured verb that has neither a page nor a redirect
 * results in a 503 Service Unavailable response after its service, if any, has
 * been called.
 * 
 * @author jbanes
 */
@Wiring
public class HypermediaRESTService implements Service
{
    private List<Parameter> parameters;
    private HypermediaVerb get;
    private HypermediaVerb post;
    private HypermediaVerb put;
    private HypermediaVerb delete;
    
    /**
     * Creates a new HypermediaRESTService with no verbs or parameters
     * configured.
     */
    public HypermediaRESTService()
    {
    }
    
    /**
     * Gets the list of parameters extracted from each request.
     *
     * @return the configured parameters, or null if none have been set
     */
    public List<Parameter> getParameters()
    {
        return parameters;
    }

    /**
     * Sets the list of parameters to extract from each request. The extracted
     * values are used for path placeholder substitution, for the parameters
     * passed to forwarded pages, and are merged with any record returned by a
     * backing service.
     *
     * @param parameters the parameters to extract from requests
     */
    public void setParameters(List<Parameter> parameters)
    {
        this.parameters = parameters;
    }
    
    /**
     * Gets the verb configuration used to handle GET requests.
     *
     * @return the GET verb configuration, or null if GET is not configured
     */
    public HypermediaVerb getGET()
    {
        return get;
    }

    /**
     * Sets the verb configuration used to handle GET requests.
     *
     * @param get the verb configuration for GET requests
     */
    public void setGET(HypermediaVerb get)
    {
        this.get = get;
    }

    /**
     * Gets the verb configuration used to handle POST requests.
     *
     * @return the POST verb configuration, or null if POST is not configured
     */
    public HypermediaVerb getPOST()
    {
        return post;
    }

    /**
     * Sets the verb configuration used to handle POST requests.
     *
     * @param post the verb configuration for POST requests
     */
    public void setPOST(HypermediaVerb post)
    {
        this.post = post;
    }

    /**
     * Gets the verb configuration used to handle PUT requests.
     *
     * @return the PUT verb configuration, or null if PUT is not configured
     */
    public HypermediaVerb getPUT()
    {
        return put;
    }

    /**
     * Sets the verb configuration used to handle PUT requests.
     *
     * @param put the verb configuration for PUT requests
     */
    public void setPUT(HypermediaVerb put)
    {
        this.put = put;
    }

    /**
     * Gets the verb configuration used to handle DELETE requests.
     *
     * @return the DELETE verb configuration, or null if DELETE is not configured
     */
    public HypermediaVerb getDELETE()
    {
        return delete;
    }

    /**
     * Sets the verb configuration used to handle DELETE requests.
     *
     * @param delete the verb configuration for DELETE requests
     */
    public void setDELETE(HypermediaVerb delete)
    {
        this.delete = delete;
    }

    private String constructPath(String path, JSONObject parameters)
    {
        StringBuffer buffer = new StringBuffer(path.length() * 2);
        String name;
        String value;
        int start;
        int end;
        
        for(var component : path.split("/"))
        {
            if(component.trim().length() < 1) continue;

            buffer.append('/');
            
            while((start = component.indexOf('{')) >= 0)
            {
                end = component.indexOf('}', start);
                
                if(end < 0) throw new ConvirganceException("Unbalanced curly braces in " + path);
                
                name = component.substring(start+1, end);
                value = parameters.getString(name);
                
                if(value == null) throw new ConvirganceException("Parameter " + name + " has not been configured and cannot be replaced in " + path);
                else component = component.replace("{" + name + "}", value);
            }
            
            buffer.append(component);
        }
        
        return buffer.toString();
    }
    
    private JSONObject getData(HttpRequest request)
    {
        var data = new JSONObject();
        
        for(String name : request.getParameterNames()) data.put(name, request.getParameter(name));
        
        return data;
    }
    
    private void callService(HttpRequest request, HypermediaVerb verb, JSONObject parameters)
    {
        var data = getData(request);
        var path = constructPath(verb.getService(), parameters);
        var results = request.call(path, verb.getMethod(), data);
        var iterator = results.iterator();

        if(iterator.hasNext()) parameters.putAll(iterator.next());
    }
    
    private JSONObject getParameters(HttpRequest request)
    {
        var parameters = new JSONObject();
        
        if(this.parameters == null) return parameters;
        
        for(var parameter : this.parameters)
        {
            parameters.put(parameter.getName(), parameter.getValue(request));
        }
        
        return parameters;
    }
    
    private HypermediaVerb getVerb(HttpRequest request)
    {
        var method = request.getMethod().toUpperCase();
        
        switch(method)
        {
            case "GET":
                return get;
                
            case "POST":
                return post;
                
            case "PUT":
                return put;
                
            case "DELETE":
                return delete;
                
            default:
                return null;
        }
    }
    
    private void handleRedirect(HypermediaVerb verb, JSONObject parameters, HttpRequest request, HttpResponse response)
    {
        var path = constructPath(verb.getRedirect(), parameters);

        if(!path.startsWith("/")) path = "/" + path;

        path = request.getContextPath() + path;

        if(request.getQueryString() != null) path += "?" + request.getQueryString();

        response.setHeader("Location", path);
        response.setStatus(303);
    }
    
    private void handleRequest(HypermediaVerb verb, HttpRequest request, HttpResponse response)
    {
        JSONObject parameters = getParameters(request);
        
        if(verb.getService() != null) callService(request, verb, parameters);
        
        if(verb.getRedirect() != null) handleRedirect(verb, parameters, request, response);
        else if(verb.getPage() != null) request.forward(verb.getPage(), parameters, response);
        else response.sendError(503, "Service is not configured with a page or redirect for " + request.getMethod().toUpperCase() + " request");
    }
    
    /**
     * Handles a request using the {@link HypermediaVerb} configured for the
     * request's HTTP method. The method is matched without regard to case
     * against GET, POST, PUT, and DELETE.<br>
     * <br>
     * If no verb is configured for the method, a 404 Not Found error is sent.
     * Otherwise the verb's service is called (when configured), its first
     * returned record is merged into the collected parameters, and the verb's
     * redirect or page is used to produce the response. If the verb defines
     * neither a redirect nor a page, a 503 error is sent.
     *
     * @param request the HTTP request to process
     * @param response the HTTP response to populate
     */
    @Override
    public void execute(HttpRequest request, HttpResponse response)
    {
        HypermediaVerb verb = getVerb(request);
        
        if(verb == null) response.sendError(404, "Not Found");
        else handleRequest(verb, request, response);
    }
}
