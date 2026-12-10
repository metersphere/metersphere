import { cloneDeep } from 'lodash-es';

import { EQUAL } from '@/components/pure/ms-advance-filter';
import { LanguageEnum } from '@/components/pure/ms-code-editor/types';
import { RequestParam } from '@/views/api-test/components/requestComposition/index.vue';

import { useI18n } from '@/hooks/useI18n';
import { getGenerateId } from '@/utils';

import {
  EnableKeyValueParam,
  ExecuteBody,
  ExecuteRequestCommonParam,
  ExecuteRequestFormBodyFormValue,
  KeyValueParam,
  RequestTaskResult,
  ResponseAssertionItem,
  ResponseDefinition,
} from '@/models/apiTest/common';
import type { MockParams } from '@/models/apiTest/mock';
import {
  FullResponseAssertionType,
  RequestAssertionCondition,
  RequestAuthType,
  RequestBodyFormat,
  RequestCaseStatus,
  RequestComposition,
  RequestContentTypeEnum,
  RequestDefinitionStatus,
  RequestExtractEnvType,
  RequestExtractExpressionEnum,
  RequestExtractExpressionRuleType,
  RequestExtractResultMatchingRule,
  RequestExtractScope,
  RequestMethods,
  RequestParamsType,
  ResponseBodyFormat,
  ResponseBodyXPathAssertionFormat,
  ResponseComposition,
} from '@/enums/apiEnum';
import { ReportStatus } from '@/enums/reportEnum';

import type { ExpressionConfig } from './fastExtraction/moreSetting.vue';

const { t } = useI18n();

// 请求 body 参数表格默认行的值
export const defaultBodyParamsItem: ExecuteRequestFormBodyFormValue = {
  key: '',
  value: '',
  paramType: RequestParamsType.STRING,
  description: '',
  required: false,
  maxLength: undefined,
  minLength: undefined,
  encode: false,
  enable: true,
  contentType: RequestContentTypeEnum.TEXT,
  files: [],
};

// 请求 header 参数表格默认行的值
export const defaultHeaderParamsItem: EnableKeyValueParam = {
  key: '',
  value: '',
  description: '',
  enable: true,
};

// 请求 query、rest 参数表格默认行的值
export const defaultRequestParamsItem: ExecuteRequestCommonParam = {
  key: '',
  value: '',
  paramType: RequestParamsType.STRING,
  description: '',
  required: false,
  maxLength: undefined,
  minLength: undefined,
  encode: false,
  enable: true,
};

// 请求的响应 response 默认的响应信息项
export const defaultResponseItem: ResponseDefinition = {
  id: getGenerateId(),
  name: 'apiTestManagement.response',
  label: 'apiTestManagement.response',
  closable: false,
  statusCode: 200,
  defaultFlag: true,
  showPopConfirm: false,
  showRenamePopConfirm: false,
  responseActiveTab: ResponseComposition.BODY,
  headers: [],
  body: {
    bodyType: ResponseBodyFormat.JSON,
    jsonBody: {
      jsonValue: '',
      enableJsonSchema: true,
      enableTransition: false,
      jsonSchemaTableData: [],
      jsonSchemaTableSelectedRowKeys: [],
    },
    xmlBody: {
      value: '',
    },
    rawBody: {
      value: '',
    },
    binaryBody: {
      description: '',
      file: undefined,
      sendAsBody: false,
    },
  },
};

// 请求的默认 body 参数
export const defaultBodyParams: ExecuteBody = {
  bodyType: RequestBodyFormat.NONE,
  formDataBody: {
    formValues: [],
  },
  wwwFormBody: {
    formValues: [],
  },
  jsonBody: {
    jsonValue: '',
    enableJsonSchema: true,
    jsonSchemaTableData: [],
    jsonSchemaTableSelectedRowKeys: [],
  },
  xmlBody: { value: '' },
  rawBody: { value: '' },
  binaryBody: {
    description: '',
    file: undefined,
    sendAsBody: false,
  },
};

// 默认的响应内容结构
export const defaultResponse: RequestTaskResult = {
  requestResults: [
    {
      body: '',
      headers: '',
      method: '',
      url: '',
      responseResult: {
        body: '',
        contentType: '',
        headers: '',
        dnsLookupTime: 0,
        downloadTime: 0,
        latency: 0,
        responseCode: 0,
        responseTime: 0,
        responseSize: 0,
        socketInitTime: 0,
        tcpHandshakeTime: 0,
        transferStartTime: 0,
        sslHandshakeTime: 0,
        vars: '',
        extractResults: [],
        assertions: [],
      },
    },
  ],
  console: '',
};

// 默认提取参数的 key-value 表格行的值
export const defaultKeyValueParamItem: KeyValueParam = {
  key: '',
  value: '',
};

// 请求的响应 response 的响应状态码集合
export const statusCodes = [200, 201, 202, 203, 204, 205, 400, 401, 402, 403, 404, 405, 500, 501, 502, 503, 504, 505];

// 用例等级选项
export const casePriorityOptions = [
  { label: 'P0', value: 'P0' },
  { label: 'P1', value: 'P1' },
  { label: 'P2', value: 'P2' },
  { label: 'P3', value: 'P3' },
];

export const apiStatusOptions = [
  {
    name: t('apiTestManagement.processing'),
    value: RequestDefinitionStatus.PROCESSING,
  },
  {
    name: t('apiTestManagement.done'),
    value: RequestDefinitionStatus.DONE,
  },
  {
    name: t('apiTestManagement.deprecate'),
    value: RequestDefinitionStatus.DEPRECATED,
  },
  {
    name: t('apiTestManagement.debugging'),
    value: RequestDefinitionStatus.DEBUGGING,
  },
];

// 用例状态选项
export const caseStatusOptions = [
  { label: 'apiTestManagement.processing', value: RequestCaseStatus.PROCESSING },
  { label: 'apiTestManagement.deprecate', value: RequestCaseStatus.DEPRECATED },
  { label: 'apiTestManagement.done', value: RequestCaseStatus.DONE },
];

// 断言xpath默认行的值
export const xpathAssertParamsItem: ResponseAssertionItem = {
  expression: '',
  expectedValue: '',
  enable: true,
  extractType: RequestExtractExpressionEnum.X_PATH,
  valid: true,
};
// @desc 断言的字段xpath和上边的defaultExtractParamItem不匹配所以添加此类型为了保存参数过滤正确
export const assertDefaultParamsItem: ResponseAssertionItem = {
  expression: '',
  condition: RequestAssertionCondition.EQUALS,
  expectedValue: '',
  enable: true,
};

// 断言 json默认值
export const jsonPathDefaultParamItem = {
  enable: true,
  expression: '',
  expectedValue: '',
  extractType: RequestExtractExpressionEnum.JSON_PATH,
  condition: EQUAL.value,
  valid: true,
};
// 断言 正则默认值
export const regexDefaultParamItem = {
  expression: '',
  enable: true,
  valid: true,
  variableType: RequestExtractEnvType.TEMPORARY,
  extractScope: RequestExtractScope.BODY,
  extractType: RequestExtractExpressionEnum.REGEX,
  expressionMatchingRule: RequestExtractExpressionRuleType.EXPRESSION,
  resultMatchingRule: RequestExtractResultMatchingRule.RANDOM,
  resultMatchingRuleNum: 1,
  responseFormat: ResponseBodyXPathAssertionFormat.XML,
  moreSettingPopoverVisible: false,
};
// 响应断言类型映射
export const responseAssertionTypeMap: Record<string, string> = {
  [FullResponseAssertionType.DOCUMENT]: 'apiTestManagement.document',
  [FullResponseAssertionType.RESPONSE_CODE]: 'apiTestManagement.responseCode',
  [FullResponseAssertionType.RESPONSE_HEADER]: 'apiTestManagement.responseHeader',
  [FullResponseAssertionType.RESPONSE_TIME]: 'apiTestManagement.responseTime',
  [FullResponseAssertionType.SCRIPT]: 'apiTestManagement.script',
  [FullResponseAssertionType.VARIABLE]: 'apiTestManagement.variable',
};
// 提取参数
export const defaultExtractParamItem: ExpressionConfig = {
  enable: true,
  variableName: '',
  variableType: RequestExtractEnvType.TEMPORARY,
  extractScope: RequestExtractScope.BODY,
  expression: '',
  extractType: RequestExtractExpressionEnum.JSON_PATH,
  expressionMatchingRule: RequestExtractExpressionRuleType.EXPRESSION,
  resultMatchingRule: RequestExtractResultMatchingRule.RANDOM,
  resultMatchingRuleNum: 1,
  responseFormat: ResponseBodyXPathAssertionFormat.XML,
  moreSettingPopoverVisible: false,
  description: '',
};
// 提取类型选项
export const extractTypeOptions = [
  // 全局参数，暂时不上
  // {
  //   label: t('apiTestDebug.globalParameter'),
  //   value: RequestExtractEnvType.GLOBAL,
  // },
  {
    label: 'apiTestDebug.envParameter',
    value: RequestExtractEnvType.ENVIRONMENT,
  },
  {
    label: 'apiTestDebug.tempParameter',
    value: RequestExtractEnvType.TEMPORARY,
  },
];
// mock 匹配规则默认项
export const defaultMatchRuleItem = {
  key: '',
  value: '',
  condition: 'EQUALS',
  description: '',
  paramType: RequestParamsType.STRING,
  files: [],
};
// mock 默认参数
export const mockDefaultParams: MockParams = {
  isNew: true,
  projectId: '',
  name: '',
  statusCode: 200,
  tags: [],
  mockMatchRule: {
    header: {
      matchRules: [],
      matchAll: true,
    },
    query: {
      matchRules: [],
      matchAll: true,
    },
    rest: {
      matchRules: [],
      matchAll: true,
    },
    body: {
      bodyType: RequestBodyFormat.NONE,
      formDataBody: {
        matchRules: [],
        matchAll: true,
      },
      wwwFormBody: {
        matchRules: [],
        matchAll: true,
      },
      jsonBody: {
        jsonValue: '',
        enableJsonSchema: true,
        jsonSchemaTableData: [],
        jsonSchemaTableSelectedRowKeys: [],
      },
      xmlBody: { value: '' },
      rawBody: { value: '' },
      binaryBody: {
        description: '',
        file: undefined,
        sendAsBody: false,
      },
    },
  },
  response: {
    statusCode: 200,
    headers: [],
    useApiResponse: false,
    apiResponseId: '',
    body: {
      bodyType: ResponseBodyFormat.JSON,
      jsonBody: {
        jsonValue: '',
        enableJsonSchema: true,
        enableTransition: false,
        jsonSchemaTableData: [],
        jsonSchemaTableSelectedRowKeys: [],
      },
      xmlBody: {
        value: '',
      },
      rawBody: {
        value: '',
      },
      binaryBody: {
        description: '',
        file: undefined,
        sendAsBody: false,
      },
    },
    delay: 0,
  },
  apiDefinitionId: '',
  uploadFileIds: [],
  linkFileIds: [],
};
export const makeMockDefaultParams = () => {
  const defaultParams = cloneDeep(mockDefaultParams);
  defaultParams.id = Date.now().toString();
  defaultParams.mockMatchRule.body.formDataBody.matchRules.push({
    ...defaultMatchRuleItem,
    id: Date.now().toString(),
  });
  defaultParams.mockMatchRule.body.wwwFormBody.matchRules.push({
    ...defaultMatchRuleItem,
    id: Date.now().toString(),
  });
  defaultParams.mockMatchRule.header.matchRules.push({ ...defaultMatchRuleItem, id: Date.now().toString() });
  defaultParams.mockMatchRule.query.matchRules.push({ ...defaultMatchRuleItem, id: Date.now().toString() });
  defaultParams.mockMatchRule.rest.matchRules.push({ ...defaultMatchRuleItem, id: Date.now().toString() });
  defaultParams.response.headers.push({ ...defaultMatchRuleItem, id: Date.now().toString() });
  return cloneDeep(defaultParams);
};
// mock 匹配规则选项
export const matchRuleOptions = [
  {
    label: 'mockManagement.equals',
    value: 'EQUALS',
  },
  {
    label: 'mockManagement.notEquals',
    value: 'NOT_EQUALS',
  },
  {
    label: 'mockManagement.lengthEquals',
    value: 'LENGTH_EQUALS',
  },
  {
    label: 'mockManagement.lengthNotEquals',
    value: 'LENGTH_NOT_EQUALS',
  },
  {
    label: 'mockManagement.lengthLarge',
    value: 'LENGTH_LARGE',
  },
  {
    label: 'mockManagement.lengthLess',
    value: 'LENGTH_SHOT',
  },
  {
    label: 'mockManagement.contain',
    value: 'CONTAINS',
  },
  {
    label: 'mockManagement.notContain',
    value: 'NOT_CONTAINS',
  },
  {
    label: 'mockManagement.empty',
    value: 'IS_EMPTY',
  },
  {
    label: 'mockManagement.notEmpty',
    value: 'IS_NOT_EMPTY',
  },
  {
    label: 'mockManagement.regular',
    value: 'REGULAR_MATCH',
  },
];
// mock 参数为文件类型的匹配规则选项
export const mockFileMatchRules = ['EQUALS', 'NOT_EQUALS', 'IS_EMPTY', 'IS_NOT_EMPTY'];

// 执行结果筛选下拉
export const lastReportStatusListOptions = computed(() => {
  return Object.keys(ReportStatus).map((key) => {
    return {
      value: key,
      label: t(ReportStatus[key].label),
    };
  });
});

// api下的创建用例弹窗也用到了defaultCaseParams
const initDefaultId = `case-${Date.now()}`;
export const defaultCaseParams: RequestParam = {
  id: initDefaultId,
  type: 'case',
  moduleId: '',
  protocol: 'HTTP',
  tags: [],
  description: '',
  priority: 'P0',
  status: RequestDefinitionStatus.PROCESSING,
  url: '',
  activeTab: RequestComposition.HEADER,
  closable: true,
  method: RequestMethods.GET,
  headers: [],
  body: cloneDeep(defaultBodyParams),
  query: [],
  rest: [],
  polymorphicName: '',
  name: '',
  path: '',
  projectId: '',
  uploadFileIds: [],
  linkFileIds: [],
  authConfig: {
    authType: RequestAuthType.NONE,
    basicAuth: {
      userName: '',
      password: '',
    },
    digestAuth: {
      userName: '',
      password: '',
    },
  },
  children: [
    {
      polymorphicName: 'MsCommonElement', // 协议多态名称，写死MsCommonElement
      assertionConfig: {
        enableGlobal: true,
        assertions: [],
      },
      postProcessorConfig: {
        enableGlobal: true,
        processors: [],
      },
      preProcessorConfig: {
        enableGlobal: true,
        processors: [],
      },
    },
  ],
  otherConfig: {
    connectTimeout: 60000,
    responseTimeout: 60000,
    certificateAlias: '',
    followRedirects: true,
    autoRedirects: false,
  },
  responseActiveTab: ResponseComposition.BODY,
  response: cloneDeep(defaultResponse),
  responseDefinition: [cloneDeep(defaultResponseItem)],
  isNew: true,
  unSaved: false,
  executeLoading: false,
  preDependency: [], // 前置依赖
  postDependency: [], // 后置依赖
  errorMessageInfo: {},
};

export const BeanShellScriptExampleMap = {
  get preOperation() {
    const { t } = useI18n();
    return `import org.apache.jmeter.protocol.http.control.HeaderManager;
import org.apache.jmeter.protocol.http.control.Header;

// ${t('project.processor.example.token')}
String token = "Bearer " + "MeterSphere 123456"; 

// ${t('project.processor.example.headerManager')}
HeaderManager headerManager = sampler.getHeaderManager();

// ${t('project.processor.example.newHeaderManager')}
if (headerManager == null) {
    sampler.setHeaderManager(new HeaderManager());
}

// ${t('project.processor.example.authHeader')}
headerManager.add(new Header("Authorization", token));

// ${t('project.processor.example.attachHeaderManager')}
sampler.setHeaderManager(headerManager);`;
  },
  get postOperation() {
    const { t } = useI18n();
    return `// ${t('project.processor.example.responseData')}
String responseData = prev.getResponseDataAsString();

// ${t('project.processor.example.logResponseData')}
log.info("Response Data: " + responseData);

// ${t('project.processor.example.processResponseData')}
// ${t('project.processor.example.storeResponseData')}
vars.put("responseData", responseData);`;
  },
  get assertion() {
    const { t } = useI18n();
    return `// ${t('project.processor.example.responseStatus')}
String responseCode = prev.getResponseCode();
// ${t('project.processor.example.expectedStatus')}
String expectedCode = "200";
// ${t('project.processor.example.assertFailure')}
if (!responseCode.equals(expectedCode)) {
    Failure = true;
    FailureMessage = "Expected response code: " + expectedCode + ", but got: " + responseCode;
}`;
  },
  get scenario() {
    const { t } = useI18n();
    return `import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.concurrent.CompletableFuture;

 // ${t('project.processor.example.newHttpClient')}
HttpClient client = HttpClient.newHttpClient();

// ${t('project.processor.example.requestUrl')}
String urlString = "https://www.baidu.com";

// ${t('project.processor.example.newHttpRequest')}
HttpRequest request = HttpRequest.newBuilder()
        .uri(URI.create(urlString))
        .GET() // ${t('project.processor.example.useGet')}
        .build();

// ${t('project.processor.example.sendRequest')}
client.sendAsync(request, HttpResponse.BodyHandlers.ofString())
        .thenAccept(response -> {
            // ${t('project.processor.example.logResponse')}
            System.out.println("Response Code: " + response.statusCode());
            System.out.println("Response Body: " + response.body());
        })
        .exceptionally(e -> {
            // ${t('project.processor.example.handleError')}
            e.printStackTrace();
            return null;
        });`;
  },
};

export const BeanShellJSR233ScriptExampleMap = {
  get preOperation() {
    return BeanShellScriptExampleMap.preOperation;
  },
  get postOperation() {
    return BeanShellScriptExampleMap.postOperation;
  },
  get assertion() {
    const { t } = useI18n();
    return `// ${t('project.processor.example.responseStatus')}
String responseCode = prev.getResponseCode();
// ${t('project.processor.example.expectedStatus')}
String expectedCode = "200";
// ${t('project.processor.example.assertFailure')}
if (!responseCode.equals(expectedCode)) {
    AssertionResult.setFailure(true);
    AssertionResult.setFailureMessage("Expected response code: " + expectedCode + ", but got: " + responseCode);
}`;
  },
  get scenario() {
    return BeanShellScriptExampleMap.scenario;
  },
};

export interface ScriptExampleMap {
  [key: string]: {
    preOperation: string;
    postOperation: string;
    assertion: string;
    scenario: string;
  };
}
// 脚本示例
export const scriptExampleMap: ScriptExampleMap = {
  [LanguageEnum.JAVASCRIPT]: {
    get preOperation() {
      const { t } = useI18n();
      return `// ${t('project.processor.example.token')}
var token = "Bearer MeterSphere 123456";

// ${t('project.processor.example.headerManager')}
var headerManager = sampler.getHeaderManager();

// ${t('project.processor.example.newHeaderManager')}
if (headerManager == null) {
    headerManager = new org.apache.jmeter.protocol.http.control.HeaderManager();
    sampler.setHeaderManager(headerManager);
}

// ${t('project.processor.example.authHeader')}
headerManager.add(new org.apache.jmeter.protocol.http.control.Header("Authorization", token));

// ${t('project.processor.example.attachHeaderManager')}
sampler.setHeaderManager(headerManager);`;
    },
    get postOperation() {
      const { t } = useI18n();
      return `// ${t('project.processor.example.responseData')}
var responseData = prev.getResponseDataAsString();

// ${t('project.processor.example.logResponseData')}
log.info("Response Data: " + responseData);
vars.put("variable_name", "variable_value");

// ${t('project.processor.example.processResponseData')}
// ${t('project.processor.example.storeResponseData')}
vars.put("responseData", responseData);`;
    },
    get assertion() {
      const { t } = useI18n();
      return `// ${t('project.processor.example.responseStatus')}
var responseCode = prev.getResponseCode();
// ${t('project.processor.example.expectedStatus')}
var expectedCode = 200;
// ${t('project.processor.example.assertFailure')}
if (responseCode != expectedCode) {
    AssertionResult.setFailure(true);
    AssertionResult.setFailureMessage(\`Expected response code: \${expectedCode}, but got: \${responseCode}\`)
}
`;
    },
    get scenario() {
      const { t } = useI18n();
      return `// ${t('project.processor.example.javaImports')}
var URL = java.net.URL;
var HttpURLConnection = java.net.HttpURLConnection;
var BufferedReader = java.io.BufferedReader;
var InputStreamReader = java.io.InputStreamReader;
var StringBuilder = java.lang.StringBuilder;

// ${t('project.processor.example.requestUrl')}
var urlString = "http://www.baidu.com";

// ${t('project.processor.example.newUrl')}
var url = new URL(urlString);

// ${t('project.processor.example.openConnection')}
var connection = url.openConnection();
connection.setRequestMethod("GET");

// ${t('project.processor.example.processResponse')}
var response = new StringBuilder();
var reader = new BufferedReader(new InputStreamReader(connection.getInputStream(), "UTF-8"));
var line;

// ${t('project.processor.example.readResponse')}
while ((line = reader.readLine()) != null) {
    response.append(line);
}

reader.close();

// ${t('project.processor.example.logBody')}
log.info("Response: " + response.toString());

// ${t('project.processor.example.disconnect')}
connection.disconnect();`;
    },
  },
  [LanguageEnum.PYTHON]: {
    get preOperation() {
      const { t } = useI18n();
      return `import urllib.request

# ${t('project.processor.example.authToken')}
token = "MeterSphere 123456"

# ${t('project.processor.example.requestHeaders')}
headers = {
    "Authorization": f"Bearer {token}"
}

# ${t('project.processor.example.url')}
url = "http://www.baidu.com/"

# ${t('project.processor.example.newRequest')}
request = urllib.request.Request(url, headers=headers)

# ${t('project.processor.example.readRequest')}
with urllib.request.urlopen(request) as response:
    # ${t('project.processor.example.logStatus')}
    status_code = response.getcode()
    log.info(f"Status Code: {status_code}")`;
    },
    get postOperation() {
      const { t } = useI18n();
      return `# ${t('project.processor.example.responseData')}
responseData = prev.getResponseDataAsString()

# ${t('project.processor.example.logResponseData')}
log.info("Response Data: " + responseData)
vars.put("variable_name", "variable_value")

# ${t('project.processor.example.processResponseData')}
# ${t('project.processor.example.storeResponseData')}
vars.put("responseData", responseData)`;
    },
    get assertion() {
      const { t } = useI18n();
      return `# ${t('project.processor.example.responseStatus')}
response_code = prev.getResponseCode()

# ${t('project.processor.example.expectedStatus')}
expected_code = '200'

# ${t('project.processor.example.assertFailure')}
if response_code != expected_code:
    AssertionResult.setFailure(True)
    AssertionResult.setFailureMessage("Expected response code: {}, but got: {}".format(expected_code, response_code))`;
    },
    get scenario() {
      const { t } = useI18n();
      return `import urllib.request

# ${t('project.processor.example.authToken')}
token = "MeterSphere 123456"

# ${t('project.processor.example.requestHeaders')}
headers = {
    "Authorization": f"Bearer {token}"
}

# ${t('project.processor.example.url')}
url = "http://www.baidu.com/"

# ${t('project.processor.example.newRequest')}
request = urllib.request.Request(url, headers=headers)

# ${t('project.processor.example.readRequest')}
with urllib.request.urlopen(request) as response:
    # ${t('project.processor.example.logStatus')}
    status_code = response.getcode()
    log.info(f"Status Code: {status_code}")`;
    },
  },
  [LanguageEnum.BEANSHELL]: BeanShellScriptExampleMap,
  [LanguageEnum.BEANSHELL_JSR233]: BeanShellJSR233ScriptExampleMap,
  [LanguageEnum.GROOVY]: {
    get preOperation() {
      const { t } = useI18n();
      return `// ${t('project.processor.example.token')}
def token = "Bearer " + "MeterSphere 123456"

// ${t('project.processor.example.headerManager')}
def headerManager = ctx.getCurrentSampler().getHeaderManager()

// ${t('project.processor.example.updateHeaders')}
if (headerManager == null) {
    headerManager = new org.apache.jmeter.protocol.http.control.HeaderManager()
    ctx.getCurrentSampler().setHeaderManager(headerManager)
}
headerManager.add(new org.apache.jmeter.protocol.http.control.Header("Authorization", token))`;
    },
    get postOperation() {
      const { t } = useI18n();
      return `// ${t('project.processor.example.responseData')}
def responseData = prev.getResponseDataAsString();

// ${t('project.processor.example.logResponseData')}
log.info("Response Data: " + responseData);
vars.put("variable_name", "variable_value");

// ${t('project.processor.example.processResponseData')}
// ${t('project.processor.example.storeResponseData')}
vars.put("responseData", responseData);`;
    },
    get assertion() {
      const { t } = useI18n();
      return `// ${t('project.processor.example.responseStatus')}
def responseCode = prev.getResponseCode()
// ${t('project.processor.example.expectedStatus')}
def expectedCode = "200"
// ${t('project.processor.example.assertFailure')}
if (responseCode != expectedCode) {
    AssertionResult.setFailure(true)
    AssertionResult.setFailureMessage("Expected response code: \${expectedCode}, but got: \${responseCode}")
}`;
    },
    get scenario() {
      const { t } = useI18n();
      return `import org.apache.http.client.methods.CloseableHttpResponse
import org.apache.http.client.methods.HttpPost
import org.apache.http.impl.client.CloseableHttpClient
import org.apache.http.impl.client.HttpClients
import org.apache.http.entity.StringEntity

// ${t('project.processor.example.newHttpClient')}
CloseableHttpClient httpClient = HttpClients.createDefault()

// ${t('project.processor.example.newPostRequest')}
HttpPost postRequest = new HttpPost("http://www.baidu.com")

// ${t('project.processor.example.setRequestBody')}
postRequest.setEntity(new StringEntity("your request body"))
CloseableHttpResponse response = httpClient.execute(postRequest)
def responseBody = response.getEntity().getContent().getText()
log.info("Response: " + responseBody)

// ${t('project.processor.example.closeResponse')}
response.close()
httpClient.close()

// ${t('project.processor.example.logBody')}
log.info("Response: " + responseBody)`;
    },
  },
};
