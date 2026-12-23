package com.smartj.dbapi.elasticsearch;

import co.elastic.clients.transport.rest5_client.low_level.Rest5Client;
import com.smartj.dbapi.core.annotation.MagicModule;
import org.ssssssss.script.annotation.Comment;

@MagicModule("elasticsearch")
public class ElasticSearchModule {

	private static final String DOC = "_doc";

	private final Rest5Client restClient;

	public ElasticSearchModule(Rest5Client restClient) {
		this.restClient = restClient;
	}

	@Comment(value = "ElasticSearch REST API")
	public ElasticSearchConnection rest(String url){
		return new ElasticSearchConnection(this.restClient, url);
	}

	public ElasticSearchIndex index(String indexName){
		return new ElasticSearchIndex(this.restClient, indexName, DOC);
	}
}
