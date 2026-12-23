package com.smartj.dbapi.datascope.service;

import net.sf.jsqlparser.expression.Expression;
import net.sf.jsqlparser.expression.ExpressionVisitorAdapter;
import net.sf.jsqlparser.expression.JdbcParameter;
import net.sf.jsqlparser.expression.LongValue;
import net.sf.jsqlparser.expression.NotExpression;
import net.sf.jsqlparser.expression.Parenthesis;
import net.sf.jsqlparser.expression.operators.conditional.AndExpression;
import net.sf.jsqlparser.expression.operators.conditional.OrExpression;
import net.sf.jsqlparser.expression.operators.relational.EqualsTo;
import net.sf.jsqlparser.expression.operators.relational.ExpressionList;
import net.sf.jsqlparser.parser.CCJSqlParserUtil;
import net.sf.jsqlparser.schema.Column;
import net.sf.jsqlparser.schema.Table;
import net.sf.jsqlparser.statement.Statement;
import net.sf.jsqlparser.statement.delete.Delete;
import net.sf.jsqlparser.statement.insert.Insert;
import net.sf.jsqlparser.statement.select.AllColumns;
import net.sf.jsqlparser.statement.select.AllTableColumns;
import net.sf.jsqlparser.statement.select.FromItem;
import net.sf.jsqlparser.statement.select.Join;
import net.sf.jsqlparser.statement.select.OrderByElement;
import net.sf.jsqlparser.statement.select.ParenthesedFromItem;
import net.sf.jsqlparser.statement.select.ParenthesedSelect;
import net.sf.jsqlparser.statement.select.PlainSelect;
import net.sf.jsqlparser.statement.select.Select;
import net.sf.jsqlparser.statement.select.SelectItem;
import net.sf.jsqlparser.statement.select.SetOperationList;
import net.sf.jsqlparser.statement.select.TableFunction;
import net.sf.jsqlparser.statement.select.Values;
import net.sf.jsqlparser.statement.select.WithItem;
import net.sf.jsqlparser.statement.update.Update;
import net.sf.jsqlparser.statement.update.UpdateSet;
import net.sf.jsqlparser.util.deparser.ExpressionDeParser;
import net.sf.jsqlparser.util.deparser.SelectDeParser;
import net.sf.jsqlparser.util.deparser.StatementDeParser;
import org.apache.commons.lang3.StringUtils;
import com.smartj.dbapi.datascope.config.MagicDatascopeConfig;
import com.smartj.dbapi.datascope.exception.DataScopeDeniedException;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * 数据权限 SQL 改写器。
 */
public class DataScopeSqlRewriter {

	private final PolicyEngine policyEngine;

	private final PolicyVariableResolver variableResolver;

	public DataScopeSqlRewriter(PolicyEngine policyEngine, PolicyVariableResolver variableResolver) {
		this.policyEngine = policyEngine;
		this.variableResolver = variableResolver;
	}

	public PolicyEngine getPolicyEngine() {
		return policyEngine;
	}

	public static class RewriteResult {

		private String sql;

		private List<Object> parameters;

		private boolean skipped;

		private boolean modified;

		private String skipReason;

		private final MaskingService.MaskPlan maskPlan = new MaskingService.MaskPlan();

		private final List<String> tables = new ArrayList<>();

		private final List<String> hits = new ArrayList<>();

		public RewriteResult(String sql, List<Object> parameters) {
			this.sql = sql;
			this.parameters = parameters;
		}

		public String getSql() {
			return sql;
		}

		public void setSql(String sql) {
			this.sql = sql;
		}

		public List<Object> getParameters() {
			return parameters;
		}

		public void setParameters(List<Object> parameters) {
			this.parameters = parameters;
		}

		public boolean isSkipped() {
			return skipped;
		}

		public void setSkipped(boolean skipped) {
			this.skipped = skipped;
		}

		public boolean isModified() {
			return modified;
		}

		public void setModified(boolean modified) {
			this.modified = modified;
		}

		public String getSkipReason() {
			return skipReason;
		}

		public void setSkipReason(String skipReason) {
			this.skipReason = skipReason;
		}

		public MaskingService.MaskPlan getMaskPlan() {
			return maskPlan;
		}

		public List<String> getTables() {
			return tables;
		}

		public List<String> getHits() {
			return hits;
		}
	}

	private static class RewriteSkippedException extends RuntimeException {
		RewriteSkippedException(String message) {
			super(message);
		}
	}

	private static class TableRef {
		final Table table;
		final String alias;
		final String qualifier;
		final TableDecision decision;
		final String normalizedTable;

		TableRef(Table table, String alias, String qualifier, TableDecision decision, String normalizedTable) {
			this.table = table;
			this.alias = alias;
			this.qualifier = qualifier;
			this.decision = decision;
			this.normalizedTable = normalizedTable;
		}
	}

	private static class RewriteState {
		final PolicyEngine.PolicyTemplate template;
		final PolicyVariableResolver.VariableContext variables;
		final MagicDatascopeConfig config;
		final IdentityHashMap<JdbcParameter, Object> paramValues = new IdentityHashMap<>();
		final MaskingService.MaskPlan maskPlan = new MaskingService.MaskPlan();
		final Set<String> tables = new LinkedHashSet<>();
		final List<String> hits = new ArrayList<>();
		boolean modified;

		RewriteState(PolicyEngine.PolicyTemplate template, PolicyVariableResolver.VariableContext variables, MagicDatascopeConfig config) {
			this.template = template;
			this.variables = variables;
			this.config = config;
		}
	}

	private static class RecordingExpressionDeParser extends ExpressionDeParser {

		private final List<JdbcParameter> nodes;

		RecordingExpressionDeParser(StringBuilder builder, List<JdbcParameter> nodes) {
			super(null, builder);
			this.nodes = nodes;
		}

		@Override
		public <S> StringBuilder visit(JdbcParameter parameter, S context) {
			nodes.add(parameter);
			return super.visit(parameter, context);
		}
	}

	public RewriteResult rewrite(String sql, List<Object> parameters, PolicyEngine.PolicyTemplate template,
								 PolicyVariableResolver.VariableContext variables, MagicDatascopeConfig config) {
		List<Object> safeParameters = parameters == null ? new ArrayList<>() : parameters;
		RewriteResult unchanged = new RewriteResult(sql, safeParameters);
		if (template == null || !template.hasApplicablePolicies() || StringUtils.isBlank(sql)) {
			return unchanged;
		}
		RewriteState state = new RewriteState(template, variables, config);
		Statement statement;
		try {
			statement = CCJSqlParserUtil.parse(sql);
		} catch (Exception e) {
			return handleFailure(unchanged, state, "SQL解析失败，已拒绝执行: " + e.getMessage(), e);
		}
		boolean batch = isBatchParameters(safeParameters);
		if (batch) {
			try {
				processBatchStatement(statement, state);
			} catch (RewriteSkippedException e) {
				return skipped(unchanged, state, e.getMessage());
			} catch (DataScopeDeniedException e) {
				throw e;
			} catch (Exception e) {
				return handleFailure(unchanged, state, "批量SQL改写失败: " + e.getMessage(), e);
			}
			RewriteResult result = new RewriteResult(sql, safeParameters);
			result.getTables().addAll(state.tables);
			result.getHits().addAll(state.hits);
			return result;
		}
		List<JdbcParameter> originalNodes = new ArrayList<>();
		try {
			deparseStatement(statement, originalNodes);
		} catch (Exception e) {
			return handleFailure(unchanged, state, "SQL参数解析失败: " + e.getMessage(), e);
		}
		if (originalNodes.size() != safeParameters.size()) {
			return handleFailure(unchanged, state,
					"SQL占位符数量与参数数量不一致(" + originalNodes.size() + " != " + safeParameters.size() + ")", null);
		}
		for (int i = 0; i < originalNodes.size(); i++) {
			state.paramValues.put(originalNodes.get(i), safeParameters.get(i));
		}
		try {
			processStatement(statement, state);
		} catch (RewriteSkippedException e) {
			return skipped(unchanged, state, e.getMessage());
		} catch (DataScopeDeniedException e) {
			throw e;
		} catch (Exception e) {
			return handleFailure(unchanged, state, "SQL改写失败: " + e.getMessage(), e);
		}
		RewriteResult result;
		if (!state.modified) {
			result = new RewriteResult(sql, safeParameters);
		} else {
			List<JdbcParameter> finalNodes = new ArrayList<>();
			String finalSql;
			try {
				finalSql = deparseStatement(statement, finalNodes);
			} catch (Exception e) {
				return handleFailure(unchanged, state, "SQL改写结果生成失败: " + e.getMessage(), e);
			}
			List<Object> finalParameters = new ArrayList<>(finalNodes.size());
			for (JdbcParameter node : finalNodes) {
				if (!state.paramValues.containsKey(node)) {
					return handleFailure(unchanged, state, "SQL改写后参数映射失败", null);
				}
				finalParameters.add(state.paramValues.get(node));
			}
			result = new RewriteResult(finalSql, finalParameters);
			result.setModified(true);
		}
		for (String key : state.maskPlan.getMaskRules().keySet()) {
			result.getMaskPlan().addMask(key, state.maskPlan.getMaskRules().get(key));
		}
		for (String key : state.maskPlan.getDeniedColumns()) {
			result.getMaskPlan().addDenied(key);
		}
		result.getTables().addAll(state.tables);
		result.getHits().addAll(state.hits);
		return result;
	}

	private RewriteResult handleFailure(RewriteResult unchanged, RewriteState state, String message, Throwable cause) {
		if (state.config.isRejectOnFail()) {
			throw new DataScopeDeniedException(message, cause);
		}
		return skipped(unchanged, state, message);
	}

	private RewriteResult skipped(RewriteResult unchanged, RewriteState state, String reason) {
		RewriteResult result = new RewriteResult(unchanged.getSql(), unchanged.getParameters());
		result.setSkipped(true);
		result.setSkipReason(reason);
		result.getTables().addAll(state.tables);
		result.getHits().addAll(state.hits);
		return result;
	}

	private void unsupported(RewriteState state, String message) {
		if (state.config.isRejectOnFail()) {
			throw new DataScopeDeniedException(message);
		}
		throw new RewriteSkippedException(message);
	}

	private boolean isBatchParameters(List<Object> parameters) {
		if (parameters == null || parameters.isEmpty()) {
			return false;
		}
		for (Object parameter : parameters) {
			if (!(parameter instanceof Object[])) {
				return false;
			}
		}
		return true;
	}

	private void processBatchStatement(Statement statement, RewriteState state) {
		if (statement instanceof Insert) {
			Insert insert = (Insert) statement;
			if (insert.getSelect() != null) {
				unsupported(state, "批量INSERT...SELECT不支持数据权限改写");
			}
			if (insert.getValues() != null && containsSelect(insert.getValues().getExpressions())) {
				unsupported(state, "批量INSERT VALUES包含子查询，不支持数据权限改写");
			}
			Table table = insert.getTable();
			if (table == null) {
				unsupported(state, "INSERT缺少目标表");
			}
			TableDecision decision = targetDecision(table, state);
			if (decision.isDenied()) {
				throw new DataScopeDeniedException("数据权限拒绝写入禁止访问的表: " + table.getName());
			}
			checkInsertColumns(insert, decision, state);
			return;
		}
		if (statement instanceof Update || statement instanceof Delete) {
			Table table = statement instanceof Update ? ((Update) statement).getTable() : ((Delete) statement).getTable();
			if (table == null) {
				unsupported(state, "SQL缺少目标表");
			}
			TableDecision decision = targetDecision(table, state);
			boolean needRewrite = decision.isDenied() || decision.hasRowFilter() || decision.hasDeniedColumns();
			if (needRewrite) {
				unsupported(state, "批量UPDATE/DELETE不支持数据权限行级改写");
			}
			return;
		}
		unsupported(state, "不支持的批量SQL语句类型: " + statement.getClass().getSimpleName());
	}

	private void processStatement(Statement statement, RewriteState state) {
		if (statement instanceof Select) {
			processSelect((Select) statement, state, Collections.emptySet());
		} else if (statement instanceof Update) {
			processUpdate((Update) statement, state);
		} else if (statement instanceof Delete) {
			processDelete((Delete) statement, state);
		} else if (statement instanceof Insert) {
			processInsert((Insert) statement, state);
		} else {
			unsupported(state, "不支持的数据权限SQL语句类型: " + statement.getClass().getSimpleName());
		}
	}

	private String deparseStatement(Statement statement, List<JdbcParameter> nodes) {
		StringBuilder builder = new StringBuilder();
		RecordingExpressionDeParser expressionDeParser = new RecordingExpressionDeParser(builder, nodes);
		SelectDeParser selectDeParser = new SelectDeParser(expressionDeParser, builder);
		expressionDeParser.setSelectVisitor(selectDeParser);
		StatementDeParser statementDeParser = new StatementDeParser(expressionDeParser, selectDeParser, builder);
		statement.accept(statementDeParser);
		return builder.toString();
	}

	private String deparseExpression(Expression expression, List<JdbcParameter> nodes) {
		StringBuilder builder = new StringBuilder();
		RecordingExpressionDeParser expressionDeParser = new RecordingExpressionDeParser(builder, nodes);
		SelectDeParser selectDeParser = new SelectDeParser(expressionDeParser, builder);
		expressionDeParser.setSelectVisitor(selectDeParser);
		expression.accept(expressionDeParser, null);
		return builder.toString();
	}

	private Set<String> processWithItems(List<WithItem<?>> withItems, RewriteState state, Set<String> inherited) {
		Set<String> ctes = new HashSet<>();
		if (inherited != null) {
			ctes.addAll(inherited);
		}
		if (withItems != null) {
			for (WithItem<?> withItem : withItems) {
				if (withItem == null) {
					continue;
				}
				String alias = withItem.getAliasName();
				if (StringUtils.isNotBlank(alias)) {
					ctes.add(PolicyEngine.normalizeTable(alias));
				}
				ParenthesedSelect parenthesedSelect = withItem.getSelect();
				if (parenthesedSelect != null) {
					processSelect(parenthesedSelect.getSelect(), state, ctes);
				} else if (withItem.getParenthesedStatement() instanceof Select) {
					processSelect((Select) withItem.getParenthesedStatement(), state, ctes);
				}
			}
		}
		return ctes;
	}

	private void processSelect(Select select, RewriteState state, Set<String> inheritedCtes) {
		if (select == null) {
			return;
		}
		Set<String> ctes = processWithItems(select.getWithItemsList(), state, inheritedCtes);
		if (select instanceof ParenthesedSelect) {
			processSelect(((ParenthesedSelect) select).getSelect(), state, ctes);
		} else if (select instanceof SetOperationList) {
			SetOperationList setOperationList = (SetOperationList) select;
			if (setOperationList.getSelects() != null) {
				for (Select child : setOperationList.getSelects()) {
					processSelect(child, state, ctes);
				}
			}
			if (setOperationList.getOrderByElements() != null) {
				for (OrderByElement orderByElement : setOperationList.getOrderByElements()) {
					traverseSubqueries(orderByElement.getExpression(), state, ctes);
				}
			}
		} else if (select instanceof PlainSelect) {
			processPlainSelect((PlainSelect) select, state, ctes);
		} else if (select instanceof Values) {
			traverseValues(((Values) select).getExpressions(), state, ctes);
		} else {
			unsupported(state, "不支持的查询结构: " + select.getClass().getSimpleName());
		}
	}

	private void processPlainSelect(PlainSelect plainSelect, RewriteState state, Set<String> ctes) {
		List<TableRef> refs = new ArrayList<>();
		processFromItem(plainSelect.getFromItem(), plainSelect, refs, state, ctes);
		if (plainSelect.getJoins() != null) {
			for (Join join : plainSelect.getJoins()) {
				processJoin(join, plainSelect, refs, state, ctes);
			}
		}
		if (plainSelect.getSelectItems() != null) {
			for (SelectItem<?> selectItem : plainSelect.getSelectItems()) {
				if (selectItem == null) {
					continue;
				}
				Expression expression = selectItem.getExpression();
				if (expression == null) {
					continue;
				}
				if (expression instanceof AllColumns || expression instanceof AllTableColumns) {
					continue;
				}
				if (expression instanceof Column) {
					handleSelectColumn((Column) expression, selectItem, refs, state);
				} else {
					traverseSubqueries(expression, state, ctes);
					handleSelectExpression(expression, selectItem, refs, state);
				}
			}
		}
		if (plainSelect.getWhere() != null) {
			traverseSubqueries(plainSelect.getWhere(), state, ctes);
		}
		if (plainSelect.getHaving() != null) {
			traverseSubqueries(plainSelect.getHaving(), state, ctes);
		}
		if (plainSelect.getGroupBy() != null && plainSelect.getGroupBy().getGroupByExpressionList() != null) {
			for (Object item : plainSelect.getGroupBy().getGroupByExpressionList()) {
				if (item instanceof Expression) {
					traverseSubqueries((Expression) item, state, ctes);
				}
			}
		}
		if (plainSelect.getOrderByElements() != null) {
			for (OrderByElement orderByElement : plainSelect.getOrderByElements()) {
				traverseSubqueries(orderByElement.getExpression(), state, ctes);
			}
		}
	}

	private void processFromItem(FromItem item, PlainSelect owner, List<TableRef> refs, RewriteState state, Set<String> ctes) {
		if (item == null) {
			return;
		}
		if (item instanceof Table) {
			Table table = (Table) item;
			String normalizedTable = PolicyEngine.normalizeTable(table.getName());
			if (ctes.contains(normalizedTable)) {
				return;
			}
			String alias = table.getAlias() == null ? null : table.getAlias().getName();
			String qualifier = StringUtils.isNotBlank(alias) ? alias : table.getName();
			TableDecision decision = state.template.decisionFor(normalizedTable);
			TableRef ref = new TableRef(table, alias, qualifier, decision, normalizedTable);
			refs.add(ref);
			state.tables.add(normalizedTable);
			applyTableDecisionToSelect(owner, ref, state);
		} else if (item instanceof ParenthesedSelect) {
			processSelect(((ParenthesedSelect) item).getSelect(), state, ctes);
		} else if (item instanceof ParenthesedFromItem) {
			ParenthesedFromItem parenthesedFromItem = (ParenthesedFromItem) item;
			processFromItem(parenthesedFromItem.getFromItem(), owner, refs, state, ctes);
			if (parenthesedFromItem.getJoins() != null) {
				for (Join join : parenthesedFromItem.getJoins()) {
					processJoin(join, owner, refs, state, ctes);
				}
			}
		} else if (item instanceof TableFunction) {
			unsupported(state, "不支持的表函数数据权限校验: " + item);
		} else if (item instanceof Values) {
			// nothing
		} else {
			unsupported(state, "不支持的FROM结构: " + item.getClass().getSimpleName());
		}
	}

	private void processJoin(Join join, PlainSelect owner, List<TableRef> refs, RewriteState state, Set<String> ctes) {
		if (join == null) {
			return;
		}
		FromItem right = join.getRightItem() != null ? join.getRightItem() : join.getFromItem();
		if (right != null) {
			processFromItem(right, owner, refs, state, ctes);
		}
		if (join.getOnExpressions() != null) {
			for (Expression onExpression : join.getOnExpressions()) {
				traverseSubqueries(onExpression, state, ctes);
			}
		}
	}

	private void applyTableDecisionToSelect(PlainSelect plainSelect, TableRef ref, RewriteState state) {
		TableDecision decision = ref.decision;
		if (decision.isDenied()) {
			if (state.config.isRejectOnDeny()) {
				throw new DataScopeDeniedException("数据权限拒绝访问表: " + ref.normalizedTable);
			}
			Expression empty = new EqualsTo(new LongValue(1), new LongValue(0));
			plainSelect.setWhere(and(plainSelect.getWhere(), parenthesis(empty)));
			state.modified = true;
			state.hits.add("DENY TABLE " + ref.normalizedTable + " -> empty");
			return;
		}
		state.maskPlan.mergeFrom(decision);
		Expression condition = buildRowFilterCondition(decision, ref, state);
		if (condition != null) {
			plainSelect.setWhere(and(plainSelect.getWhere(), parenthesis(condition)));
			state.modified = true;
		}
	}

	private Expression buildRowFilterCondition(TableDecision decision, TableRef ref, RewriteState state) {
		if (!decision.hasRowFilter()) {
			return null;
		}
		Expression condition = null;
		if (!decision.isAllowAllRows()) {
			if (decision.getAllowFilters().isEmpty()) {
				throw new DataScopeDeniedException("数据权限策略缺少行过滤条件，拒绝访问表: " + ref.normalizedTable);
			}
			Expression allowCondition = null;
			for (String rawFilter : decision.getAllowFilters()) {
				Expression filter = buildFilter(rawFilter, ref.qualifier, state);
				state.hits.add("ALLOW ROW " + ref.normalizedTable + " " + rawFilter);
				allowCondition = or(allowCondition, parenthesis(filter));
			}
			condition = allowCondition;
		}
		for (String rawFilter : decision.getDenyFilters()) {
			Expression filter = buildFilter(rawFilter, ref.qualifier, state);
			state.hits.add("DENY ROW " + ref.normalizedTable + " " + rawFilter);
			Expression notFilter = new NotExpression(parenthesis(filter));
			condition = condition == null ? notFilter : and(condition, parenthesis(notFilter));
		}
		return condition;
	}

	private Expression buildFilter(String rawFilter, String qualifier, RewriteState state) {
		PolicyVariableResolver.ResolvedFilter resolved = variableResolver.resolve(rawFilter, state.variables);
		Expression expression;
		try {
			expression = CCJSqlParserUtil.parseCondExpression(resolved.getSql());
		} catch (Exception e) {
			if (state.config.isRejectOnFail()) {
				throw new DataScopeDeniedException("数据权限rowFilter解析失败: " + rawFilter, e);
			}
			throw new RewriteSkippedException("数据权限rowFilter解析失败: " + rawFilter);
		}
		if (StringUtils.isNotBlank(qualifier)) {
			qualifyColumns(expression, qualifier);
		}
		List<JdbcParameter> nodes = new ArrayList<>();
		deparseExpression(expression, nodes);
		if (nodes.size() != resolved.getParameters().size()) {
			throw new DataScopeDeniedException("数据权限rowFilter占位符数量不匹配: " + rawFilter);
		}
		for (int i = 0; i < nodes.size(); i++) {
			state.paramValues.put(nodes.get(i), resolved.getParameters().get(i));
		}
		return expression;
	}

	private void qualifyColumns(Expression expression, String qualifier) {
		expression.accept(new ExpressionVisitorAdapter<Void>() {
			@Override
			public <S> Void visit(Column column, S context) {
				if (StringUtils.isBlank(column.getTableName())) {
					column.setTable(new Table(qualifier));
				}
				return null;
			}
		}, null);
	}

	private void handleSelectColumn(Column column, SelectItem<?> selectItem, List<TableRef> refs, RewriteState state) {
		String resultKey = selectItem.getAlias() != null ? selectItem.getAlias().getName() : column.getColumnName();
		applyColumnPolicies(column, resultKey, resultKey, refs, state);
	}

	private void handleSelectExpression(Expression expression, SelectItem<?> selectItem, List<TableRef> refs, RewriteState state) {
		List<Column> columns = new ArrayList<>();
		expression.accept(new ExpressionVisitorAdapter<Void>() {
			@Override
			public <S> Void visit(Column column, S context) {
				columns.add(column);
				return null;
			}

			@Override
			public <S> Void visit(Select select, S context) {
				return null;
			}

			@Override
			public <S> Void visit(ParenthesedSelect select, S context) {
				return null;
			}
		}, null);
		if (columns.isEmpty()) {
			return;
		}
		String resultKey = selectItem.getAlias() != null ? selectItem.getAlias().getName() : null;
		String expressionText = null;
		for (Column column : columns) {
			if (expressionText == null) {
				expressionText = expression.toString();
			}
			applyColumnPolicies(column, resultKey, expressionText, refs, state);
		}
	}

	private void applyColumnPolicies(Column column, String resultKey, String fallbackExpression, List<TableRef> refs, RewriteState state) {
		List<TableDecision.ColumnPolicy> matchedPolicies = new ArrayList<>();
		List<TableRef> matchedRefs = new ArrayList<>();
		String columnTable = column.getTableName();
		String normalizedColumn = PolicyEngine.normalizeSqlColumn(column.getColumnName());
		if (StringUtils.isNotBlank(columnTable)) {
			String tableKey = PolicyEngine.normalizeTable(columnTable);
			for (TableRef ref : refs) {
				String aliasKey = ref.alias == null ? null : PolicyEngine.normalizeTable(ref.alias);
				if (tableKey.equals(aliasKey) || tableKey.equals(ref.normalizedTable)) {
					TableDecision.ColumnPolicy candidate = ref.decision.getSqlColumns().get(normalizedColumn);
					if (candidate != null) {
						matchedPolicies.add(candidate);
						matchedRefs.add(ref);
					}
				}
			}
		} else {
			for (TableRef ref : refs) {
				TableDecision.ColumnPolicy candidate = ref.decision.getSqlColumns().get(normalizedColumn);
				if (candidate != null) {
					matchedPolicies.add(candidate);
					matchedRefs.add(ref);
				}
			}
		}
		if (matchedPolicies.isEmpty()) {
			return;
		}
		TableDecision.ColumnPolicy denyPolicy = null;
		TableDecision.ColumnPolicy maskPolicy = null;
		TableRef denyRef = null;
		TableRef maskRef = null;
		for (int i = 0; i < matchedPolicies.size(); i++) {
			TableDecision.ColumnPolicy candidate = matchedPolicies.get(i);
			if (candidate.isDeny()) {
				if (denyPolicy == null) {
					denyPolicy = candidate;
					denyRef = matchedRefs.get(i);
				}
			} else if (StringUtils.isNotBlank(candidate.getMaskRule()) && maskPolicy == null) {
				maskPolicy = candidate;
				maskRef = matchedRefs.get(i);
			}
		}
		if (denyPolicy == null && maskPolicy == null) {
			return;
		}
		if (StringUtils.isBlank(resultKey)) {
			unsupported(state, "查询表达式引用敏感列时必须显式指定列别名: " + (fallbackExpression == null ? column.getFullyQualifiedName() : fallbackExpression));
			return;
		}
		if (denyPolicy != null) {
			if (state.config.isRejectOnDeny()) {
				throw new DataScopeDeniedException("数据权限拒绝访问列: " + column.getFullyQualifiedName()
						+ " (表 " + denyRef.normalizedTable + ")");
			}
			state.maskPlan.addDenied(resultKey);
			state.hits.add("SELECT DENY COLUMN " + denyRef.normalizedTable + "." + denyPolicy.getColumn());
		} else if (maskPolicy != null) {
			state.maskPlan.addMask(resultKey, maskPolicy.getMaskRule());
			state.hits.add("SELECT MASK COLUMN " + maskRef.normalizedTable + "." + maskPolicy.getColumn()
					+ " rule=" + maskPolicy.getMaskRule());
		}
	}

	private void traverseSubqueries(Expression expression, RewriteState state, Set<String> ctes) {
		if (expression == null) {
			return;
		}
		try {
			expression.accept(new ExpressionVisitorAdapter<Void>() {
				@Override
				public <S> Void visit(Select select, S context) {
					processSelect(select, state, ctes);
					return null;
				}

				@Override
				public <S> Void visit(ParenthesedSelect select, S context) {
					processSelect(select.getSelect(), state, ctes);
					return null;
				}
			}, null);
		} catch (RewriteSkippedException e) {
			throw e;
		} catch (DataScopeDeniedException e) {
			throw e;
		} catch (Exception e) {
			unsupported(state, "SQL子查询解析失败: " + e.getMessage());
		}
	}

	private void processUpdate(Update update, RewriteState state) {
		Set<String> ctes = processWithItems(update.getWithItemsList(), state, Collections.emptySet());
		if (update.getFromItem() != null || (update.getJoins() != null && !update.getJoins().isEmpty())
				|| (update.getStartJoins() != null && !update.getStartJoins().isEmpty())) {
			unsupported(state, "不支持的多表UPDATE数据权限改写");
		}
		Table table = update.getTable();
		if (table == null) {
			unsupported(state, "UPDATE缺少目标表");
			return;
		}
		TableDecision decision = targetDecision(table, state);
		if (update.getUpdateSets() != null) {
			for (UpdateSet updateSet : update.getUpdateSets()) {
				if (updateSet == null) {
					continue;
				}
				if (updateSet.getColumns() != null) {
					for (Column column : updateSet.getColumns()) {
						checkWriteColumn(column, decision, state, "UPDATE");
					}
				}
				if (updateSet.getValues() != null) {
					for (Object value : updateSet.getValues()) {
						if (value instanceof Expression) {
							traverseSubqueries((Expression) value, state, ctes);
						}
					}
				}
			}
		}
		if (update.getSelect() != null) {
			processSelect(update.getSelect(), state, ctes);
		}
		if (update.getWhere() != null) {
			traverseSubqueries(update.getWhere(), state, ctes);
		}
		rewriteWriteWhere(table, decision, state, update::getWhere, update::setWhere, "UPDATE");
		if (update.getOrderByElements() != null) {
			for (OrderByElement orderByElement : update.getOrderByElements()) {
				traverseSubqueries(orderByElement.getExpression(), state, ctes);
			}
		}
	}

	private void processDelete(Delete delete, RewriteState state) {
		Set<String> ctes = processWithItems(delete.getWithItemsList(), state, Collections.emptySet());
		if ((delete.getJoins() != null && !delete.getJoins().isEmpty())
				|| (delete.getUsingList() != null && !delete.getUsingList().isEmpty())) {
			unsupported(state, "不支持的多表DELETE数据权限改写");
		}
		Table table = delete.getTable();
		if (table == null) {
			unsupported(state, "DELETE缺少目标表");
			return;
		}
		TableDecision decision = targetDecision(table, state);
		if (delete.getWhere() != null) {
			traverseSubqueries(delete.getWhere(), state, ctes);
		}
		rewriteWriteWhere(table, decision, state, delete::getWhere, delete::setWhere, "DELETE");
		if (delete.getOrderByElements() != null) {
			for (OrderByElement orderByElement : delete.getOrderByElements()) {
				traverseSubqueries(orderByElement.getExpression(), state, ctes);
			}
		}
	}

	private void processInsert(Insert insert, RewriteState state) {
		Set<String> ctes = processWithItems(insert.getWithItemsList(), state, Collections.emptySet());
		Table table = insert.getTable();
		if (table == null) {
			unsupported(state, "INSERT缺少目标表");
			return;
		}
		TableDecision decision = targetDecision(table, state);
		if (decision.isDenied()) {
			throw new DataScopeDeniedException("数据权限拒绝写入禁止访问的表: " + PolicyEngine.normalizeTable(table.getName()));
		}
		checkInsertColumns(insert, decision, state);
		if (insert.getValues() != null) {
			traverseValues(insert.getValues().getExpressions(), state, ctes);
		}
		if (insert.getSelect() != null) {
			processSelect(insert.getSelect(), state, ctes);
		}
		checkUpdateSets(insert.getSetUpdateSets(), decision, state, ctes, "INSERT");
		checkUpdateSets(insert.getDuplicateUpdateSets(), decision, state, ctes, "INSERT");
	}

	private void checkUpdateSets(List<UpdateSet> updateSets, TableDecision decision, RewriteState state,
								 Set<String> ctes, String operation) {
		if (updateSets == null) {
			return;
		}
		for (UpdateSet updateSet : updateSets) {
			if (updateSet == null) {
				continue;
			}
			if (updateSet.getColumns() != null) {
				for (Column column : updateSet.getColumns()) {
					checkWriteColumn(column, decision, state, operation);
				}
			}
			if (updateSet.getValues() != null) {
				for (Object value : updateSet.getValues()) {
					if (value instanceof Expression) {
						traverseSubqueries((Expression) value, state, ctes);
					}
				}
			}
		}
	}

	private void traverseValues(Expression expression, RewriteState state, Set<String> ctes) {
		if (expression == null) {
			return;
		}
		if (expression instanceof ExpressionList) {
			for (Object item : (ExpressionList<?>) expression) {
				if (item instanceof Expression) {
					traverseValues((Expression) item, state, ctes);
				}
			}
			return;
		}
		traverseSubqueries(expression, state, ctes);
	}

	private boolean containsSelect(Expression expression) {
		if (expression == null) {
			return false;
		}
		if (expression instanceof net.sf.jsqlparser.statement.select.Select) {
			return true;
		}
		if (expression instanceof ExpressionList) {
			for (Object item : (ExpressionList<?>) expression) {
				if (item instanceof Expression && containsSelect((Expression) item)) {
					return true;
				}
			}
			return false;
		}
		final boolean[] found = new boolean[]{false};
		try {
			expression.accept(new ExpressionVisitorAdapter<Void>() {
				@Override
				public <S> Void visit(Select select, S context) {
					found[0] = true;
					return null;
				}

				@Override
				public <S> Void visit(ParenthesedSelect select, S context) {
					found[0] = true;
					return null;
				}
			}, null);
		} catch (Exception ignored) {
		}
		return found[0];
	}

	private void checkInsertColumns(Insert insert, TableDecision decision, RewriteState state) {
		ExpressionList<Column> columns = insert.getColumns();
		if (columns != null && !columns.isEmpty()) {
			for (Column column : columns) {
				checkWriteColumn(column, decision, state, "INSERT");
			}
		} else if (decision.hasDeniedColumns()) {
			throw new DataScopeDeniedException("INSERT未指定列清单，无法校验禁止写入列: "
					+ PolicyEngine.normalizeTable(insert.getTable() == null ? null : insert.getTable().getName()));
		}
	}

	private void checkWriteColumn(Column column, TableDecision decision, RewriteState state, String operation) {
		TableDecision.ColumnPolicy policy = decision.getSqlColumns().get(PolicyEngine.normalizeSqlColumn(column.getColumnName()));
		if (policy != null && policy.isDeny()) {
			state.hits.add(operation + " DENY COLUMN " + policy.getColumn());
			throw new DataScopeDeniedException("数据权限拒绝" + operation + "被禁止的列: " + policy.getColumn());
		}
	}

	private TableDecision targetDecision(Table table, RewriteState state) {
		String normalizedTable = PolicyEngine.normalizeTable(table.getName());
		state.tables.add(normalizedTable);
		return state.template.decisionFor(normalizedTable);
	}

	private void rewriteWriteWhere(Table table, TableDecision decision, RewriteState state,
								   Supplier<Expression> whereGetter, Consumer<Expression> whereSetter, String operation) {
		String alias = table.getAlias() == null ? null : table.getAlias().getName();
		String qualifier = StringUtils.isNotBlank(alias) ? alias : table.getName();
		TableRef ref = new TableRef(table, alias, qualifier, decision, PolicyEngine.normalizeTable(table.getName()));
		if (decision.isDenied()) {
			if (state.config.isRejectOnDeny()) {
				throw new DataScopeDeniedException("数据权限拒绝" + operation + "表: " + ref.normalizedTable);
			}
			Expression empty = new EqualsTo(new LongValue(1), new LongValue(0));
			whereSetter.accept(and(whereGetter.get(), parenthesis(empty)));
			state.modified = true;
			state.hits.add("DENY TABLE " + ref.normalizedTable + " -> " + operation + " empty");
			return;
		}
		Expression condition = buildRowFilterCondition(decision, ref, state);
		if (condition != null) {
			whereSetter.accept(and(whereGetter.get(), parenthesis(condition)));
			state.modified = true;
		}
	}

	private static Expression and(Expression left, Expression right) {
		if (left == null) {
			return right;
		}
		if (right == null) {
			return left;
		}
		return new AndExpression(left, right);
	}

	private static Expression or(Expression left, Expression right) {
		if (left == null) {
			return right;
		}
		if (right == null) {
			return left;
		}
		return new OrExpression(left, right);
	}

	private static Parenthesis parenthesis(Expression expression) {
		Parenthesis parenthesis = new Parenthesis();
		parenthesis.add(expression);
		return parenthesis;
	}
}
