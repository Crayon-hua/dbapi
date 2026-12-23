package com.smartj.dbapi.elasticsearch;

import co.elastic.clients.transport.rest5_client.low_level.Request;
import co.elastic.clients.transport.rest5_client.low_level.Response;
import co.elastic.clients.transport.rest5_client.low_level.Rest5Client;
import org.apache.hc.core5.http.ContentType;
import org.apache.hc.core5.http.HttpEntity;
import org.apache.hc.core5.http.ParseException;
import org.apache.hc.core5.http.io.entity.EntityUtils;
import org.apache.hc.core5.http.io.entity.StringEntity;
import com.smartj.dbapi.utils.JsonUtils;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

public class ElasticSearchRest {

	private final Rest5Client restClient;

	private String method;

	private String endpoint = "/";

	private HttpEntity entity;

	protected final Map<String, String> parameters = new HashMap<>();

	public ElasticSearchRest(Rest5Client restClient) {
		this.restClient = restClient;
	}

	ElasticSearchRest endpoint(String endpoint) {
		this.endpoint = endpoint;
		return this;
	}

	Response doGet() throws IOException {
		this.method = "GET";
		return execute();
	}

	Response doPost() throws IOException {
		this.method = "POST";
		return execute();
	}

	Response doDelete() throws IOException {
		this.method = "DELETE";
		return execute();
	}

	Response doPut() throws IOException {
		this.method = "PUT";
		return execute();
	}

	ElasticSearchRest json(Object data) {
		if (data == null) {
			return this;
		}
		String json;
		if (data instanceof CharSequence) {
			json = data.toString();
		} else {
			json = JsonUtils.toJsonString(data);
		}
		if (json != null) {
			this.entity = new StringEntity(json, ContentType.APPLICATION_JSON);
		}
		return this;
	}

	private Response execute() throws IOException {
		Request request = new Request(method, this.endpoint);
		request.addParameters(parameters);
		request.setEntity(entity);
		return this.restClient.performRequest(request);
	}

	Object processResponse(Response response) throws IOException {
		int code = response.getStatusCode();
		if (code >= 200 && code < 300) {
			HttpEntity entity = response.getEntity();
			String resp;
			try {
				resp = EntityUtils.toString(entity, StandardCharsets.UTF_8);
			} catch (ParseException e) {
				throw new IOException(e);
			}
			String contentType = entity.getContentType();
			if (contentType != null
					&& ContentType.APPLICATION_JSON.getMimeType().equals(ContentType.parse(contentType).getMimeType())) {
				return JsonUtils.readValue(resp, Object.class);
			}
		}
		return response;
	}
}
