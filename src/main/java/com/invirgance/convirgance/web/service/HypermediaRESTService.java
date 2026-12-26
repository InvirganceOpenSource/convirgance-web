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
    
    public List<Parameter> getParameters()
    {
        return parameters;
    }

    public void setParameters(List<Parameter> parameters)
    {
        this.parameters = parameters;
    }
    
    public HypermediaVerb getGET()
    {
        return get;
    }

    public void setGET(HypermediaVerb get)
    {
        this.get = get;
    }

    public HypermediaVerb getPOST()
    {
        return post;
    }

    public void setPOST(HypermediaVerb post)
    {
        this.post = post;
    }

    public HypermediaVerb getPUT()
    {
        return put;
    }

    public void setPUT(HypermediaVerb put)
    {
        this.put = put;
    }

    public HypermediaVerb getDELETE()
    {
        return delete;
    }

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
    
    @Override
    public void execute(HttpRequest request, HttpResponse response)
    {
        HypermediaVerb verb = getVerb(request);
        
        if(verb == null) response.sendError(404, "Not Found");
        else handleRequest(verb, request, response);
    }
}
