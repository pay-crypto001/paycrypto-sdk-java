package mmTest;

import com.paycrypto.open.api.util.HttpUtil;
import com.alibaba.fastjson.JSONObject;
import org.junit.Before;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * MM Open API - SGB 虚拟账户（Virtual Account）测试
 *
 * 接口清单（base: /api/v1/mm/va，个人/企业接口分离，不再有 client_type 参数）：
 *   POST /apply/basic/individual      申请虚拟账户 - 第1步 BASIC INFORMATION（个人基本信息 + 身份/住址文件）
 *   POST /apply/basic/corporate       申请虚拟账户 - 第1步 BASIC INFORMATION（企业基本信息 + 企业文件）
 *   POST /apply/financial/individual      申请虚拟账户 - 第2步 FINANCIAL DECLARATION（个人）
 *   POST /apply/financial/corporate       申请虚拟账户 - 第2步 FINANCIAL DECLARATION（企业）
 *   POST /apply/questionnaire/individual  申请虚拟账户 - 第3步 VIRTUAL ASSET CLIENT QUESTIONNAIRE（个人）
 *   POST /apply/questionnaire/corporate   申请虚拟账户 - 第3步 VIRTUAL ASSET CLIENT QUESTIONNAIRE（企业）
 *   GET  /list                            查询当前客户的虚拟账户申请/账户列表
 *
 * 注意：
 * 1. 三步有先后顺序：basic -> financial -> questionnaire；三步按 (客户, 币种) 合并到同一条申请
 * 2. 重复调用为修改：只有 0-待审核 / 2-已拒绝 / 3-开通失败 的申请允许重新提交（会覆盖对应步骤的内容并回到待审核）；
 *    已通过(1)的申请不允许再调用
 * 3. 申请人类型由接口路径决定（individual / corporate），同一币种的三步必须调用同一类型的接口
 * 4. documents 需要传真实图片的 base64（jpg/jpeg/png/bmp，单文件 ≤4MB），file_name 由服务端生成（无需下游传），
 *    服务端上传 S3 后只存 file_url，base64 不会持久化
 * 5. 响应中 kyc_basic / kyc_financial / kyc_questionnaire 分别对应三步提交的数据
 * 6. 服务端使用 snake_case 接收参数（spring.jackson.property-naming-strategy=SNAKE_CASE）
 */
public class mmVaTest {

    String host = "https://mmapi-sandbox.paycrypto.com";
    private static final String apiPassphrase = "123123";

    //xxx
    private static final String apiKey = "beea25b058f4418dbb7eb6ea2a7d5767";
    //xxx
    private static final String apiSecret = "4de93682-7d65-44af-939d-719fa599b916";

    private static final String base64img = "data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAZ4AAACqCAIAAAASgr5XAAAACXBIWXMAAA7EAAAOxAGVKw4bAAAFHElEQVR4nO3dMU8UaQDH4VddJWQlBCSX7UhMriBaYHOdV2xojoLExoqGhthsJR9DKhpCQ0NlY0LhNWSL8wNIYyiuIiG5jeEwBNCoBK7Y3RM4vFgYYP8+TwMzu+y8NL+8M/NO9trx8XEByHL9sgcA8P1JGxBI2oBA0gYEkjYgkLQBgaQNCCRtQCBpAwJJGxBI2oBA0gYEkjYgkLQBgaQNCCRtQCBpAwJJGxBI2oBA0gYEkjYgkLQBgaQNCCRtQCBpAwJJGxBI2oBA0gYEkjYgkLQBgaQNCCRtQCBpAwJJGxBI2oBA0gYEkjYgkLQBgaQNCFS57AFcdfWF1mUP4YfQbNQuewhEMWsDAkkbEEjagEDSBgSSNiCQtAGBpA0IJG1AIEt2r57x4dWH1/9Y2H72ldfnpmv3Wq2Zte6bfykrSzvPT79hcuj/jrC/tTf14qCUUsrgcuPmm5PHmhhp1j7XV3a/x38Cl0baes7gvaHDNyuDy43+0e6uJ43ak/ZvHz8tLu2UUjY32u0bXG70l41uB9smRlYHLmHccJGkrddM3Bx993mm7JaF3VKq87P9fy2dnd/NdX528zdWa451du1v7U3tXfSQ4eK51tZbqvN3K/sHh52t8b6f338+/7x1YHi13bV3H+oLrfpCa3HrqHz8tNI5D4VwZm1XU2WyUZv8snn0+tXbp+ulTPQ/6Cv7pTI/W3vQ13mt2eg/+ZebG603pZS9namFUtrXzhq19nytvnRu184cq5RS6X5m97jQa6Ttajp8ec5thMHlseub747ulMOnS61Sytz0SFk5527D3HQptZFmo1I6s7btUsrjRz81GwOlHL3eOvqGY0Fvk7beMX6jbB38XqrTne3Be0OV0dMTri+3Plvb9ZVSSnV+dqDZ6N/caM28eNu5i+o2Aj8Aaesd6zsz6+Xxo2p3e3dm4cQSjfaSkbOX0g6eLh2UUp2frTUbX5ud/feE1HkoPU/aetbESPPu0WJ7Rdv48OrDyp+v3p4q1/jw6sNbt0tpX4Crr533IeM37nz8tHhqWVx1frZ63luhl0hbz1rbrk+MNBu13zY+lLFbf2+0zs6z1nemOnsGlxu15lhn1dupxb33b91+/+F5gTTS1svWtutrZW66NlkOX56elI2eWMv2Rd+t9uLe/a1SSinjw78OHb1+5cEDAknbFXDizPFf337969lK69n48GpjpJy4lLZ55gmEk7q3EebunzfXgwjXjo+PL3sMV5qvfbkYvvaF78vTCEAgaQMCSRsQSNqAQNIGBJI2IJC0AYGkDQhkyS4QyKwNCCRtQCBpAwJJGxBI2oBA0gYEkjYgkLQBgaQNCCRtQCBpAwJJGxBI2oBA0gYEkjYgkLQBgaQNCCRtQCBpAwJJGxBI2oBA0gYEkjYgkLQBgaQNCCRtQCBpAwJJGxBI2oBA0gYEkjYgkLQBgaQNCCRtQCBpAwJJGxBI2oBA0gYEkjYgkLQBgaQNCCRtQCBpAwJJGxBI2oBA0gYEkjYgkLQBgaQNCCRtQCBpAwJJGxBI2oBA0gYEkjYgkLQBgaQNCCRtQCBpAwJJGxBI2oBA0gYEkjYgkLQBgaQNCCRtQCBpAwJJGxBI2oBA0gYEkjYgkLQBgaQNCCRtQCBpAwJJGxBI2oBA0gYEkjYgkLQBgaQNCCRtQCBpAwJJGxBI2oBA0gYEkjYgkLQBgaQNCCRtQCBpAwJJGxBI2oBA0gYEkjYgkLQBgaQNCCRtQCBpAwL9AyMsGGQAeQgsAAAAAElFTkSuQmCC";
    @Before
    public void setUp() throws Exception {
        HttpUtil.init(host, apiKey, apiSecret, apiPassphrase);
    }

    /**
     * 第1步：提交 BASIC INFORMATION（个人）
     * 必需文件：PROOF_OF_IDENTITY + PROOF_OF_RESIDENTIAL_ADDRESS
     *
     * ⚠️ 请先把 file_base64 替换为真实图片的 base64 再运行
     */
    @Test
    public void postApplyVaRetailBasic() throws Exception {
        Map<String, Object> req = new HashMap<>();
        req.put("currency", "EGP");
        req.put("mail", "customer@example.com");
        req.put("nationality", "SGP");
        req.put("country", "SGP");
        req.put("city", "Singapore");
        // 格式 ddMMyyyy，个人为出生日期
        req.put("date", "01011990");
        // P-护照 N-国民身份证
        req.put("id_type", "P");
        req.put("id_number", "E1234567A");

        // ---------- 个人基本信息 ----------
        req.put("first_name", "John");
        req.put("middle_name", "Michael");
        req.put("last_name", "Doe");
        req.put("contact_number", "+6591234567");
        req.put("occupation", "Software Engineer");
        req.put("address_line1", "1 Raffles Place");
        req.put("address_line2", "20-61");
        req.put("state_province", "Central Region");
        req.put("postal_code", "048616");

        // 身份/住址文件：个人必需 PROOF_OF_IDENTITY + PROOF_OF_RESIDENTIAL_ADDRESS
        List<Map<String, Object>> documents = new ArrayList<>();
        documents.add(buildDocument("PROOF_OF_IDENTITY", base64img));
        documents.add(buildDocument("PROOF_OF_RESIDENTIAL_ADDRESS", base64img));
        req.put("documents", documents);

         HttpUtil.post("/api/v1/mm/va/apply/basic/individual", "", JSONObject.toJSONString(req));
    }

    /**
     * 第2步：提交 FINANCIAL DECLARATION（个人）
     * 资金来源/财富来源/税务申报；每个申报的选项建议附 SOURCE_OF_FUNDS_PROOF / SOURCE_OF_WEALTH_PROOF
     *
     * ⚠️ 必须先执行 postApplyVaRetailBasic（同币种 basic 未提交会报错）
     */
    @Test
    public void postApplyVaRetailFinancial() throws Exception {
        Map<String, Object> req = new HashMap<>();
        req.put("currency", "EGP");

        // 资金来源，多选；个人可选值见文档
        req.put("source_of_funds", Arrays.asList("EMPLOYMENT_INCOME", "INVESTMENTS_OR_TRADING"));
        // 财富来源，多选，必填（与资金来源相同也需显式传）
        req.put("source_of_wealth", Arrays.asList("EMPLOYMENT_INCOME", "INVESTMENTS_OR_TRADING"));

        // 税务申报（税收居民辖区），至少一条
        List<Map<String, Object>> taxDeclarations = new ArrayList<>();
        Map<String, Object> tax = new HashMap<>();
        tax.put("country_of_jurisdiction", "SGP");
        taxDeclarations.add(tax);
        req.put("tax_declarations", taxDeclarations);

        // 资金来源/财富来源证明文件（可选，但申报的每个选项建议附一份证明）
        List<Map<String, Object>> documents = new ArrayList<>();
        documents.add(buildDocument("SOURCE_OF_FUNDS_PROOF", base64img));
        req.put("documents", documents);

         HttpUtil.post("/api/v1/mm/va/apply/financial/individual", "", JSONObject.toJSONString(req));
    }

    /**
     * 第1步：提交 BASIC INFORMATION（企业）
     * 必需文件：CERTIFICATE_OF_INCORPORATION + (ANNUAL_RETURNS_FILING 或 CERTIFICATE_OF_INCUMBENCY)
     *
     * ⚠️ 请先把 file_base64 替换为真实图片的 base64 再运行
     */
    @Test
    public void postApplyVaCorporateBasic() throws Exception {
        Map<String, Object> req = new HashMap<>();
        req.put("currency", "MAD");
        req.put("mail", "finance@acme.com");
        // 公司注册名
        req.put("full_name", "ACME Trading Pte. Ltd.");
        // 企业：公司注册国
        req.put("country", "SGP");
        req.put("city", "Singapore");
        // 格式 ddMMyyyy，企业为公司成立日期
        req.put("date", "15032015");
        // 企业：公司注册号
        req.put("id_number", "201506789K");

        // ---------- 企业联系人 + 注册地址 ----------
        req.put("first_name", "Jane");
        req.put("last_name", "Smith");
        req.put("contact_number", "+6562345678");
        req.put("business_nature", "International trade");
        req.put("address_line1", "10 Anson Road");
        req.put("address_line2", "15-02");
        req.put("state_province", "Central Region");
        req.put("postal_code", "079903");

        // ---------- 主要营业地址（principal_address_line1 / principal_city / principal_country 必填） ----------
        req.put("principal_address_line1", "10 Anson Road");
        req.put("principal_address_line2", "15-02");
        req.put("principal_city", "Singapore");
        req.put("principal_country", "SGP");
        req.put("principal_state_province", "Central Region");
        req.put("principal_postal_code", "079903");

        // 企业文件：CERTIFICATE_OF_INCORPORATION + (ANNUAL_RETURNS_FILING 或 CERTIFICATE_OF_INCUMBENCY)
        List<Map<String, Object>> documents = new ArrayList<>();
        documents.add(buildDocument("CERTIFICATE_OF_INCORPORATION", base64img));
        documents.add(buildDocument("ANNUAL_RETURNS_FILING", base64img));
        req.put("documents", documents);

         HttpUtil.post("/api/v1/mm/va/apply/basic/corporate", "", JSONObject.toJSONString(req));
    }

    /**
     * 第2步：提交 FINANCIAL DECLARATION（企业）
     *
     * ⚠️ 必须先执行 postApplyVaCorporateBasic（同币种 basic 未提交会报错）
     */
    @Test
    public void postApplyVaCorporateFinancial() throws Exception {
        Map<String, Object> req = new HashMap<>();
        req.put("currency", "MAD");

        // 资金来源，多选；企业可选值见文档
        req.put("source_of_funds", Arrays.asList("BUSINESS_ACTIVITY"));
        // 财富来源，多选，必填
        req.put("source_of_wealth", Arrays.asList("BUSINESS_ACTIVITY"));

        List<Map<String, Object>> taxDeclarations = new ArrayList<>();
        Map<String, Object> tax = new HashMap<>();
        tax.put("country_of_jurisdiction", "SGP");
        taxDeclarations.add(tax);
        req.put("tax_declarations", taxDeclarations);

        List<Map<String, Object>> documents = new ArrayList<>();
        documents.add(buildDocument("SOURCE_OF_FUNDS_PROOF", base64img));
        req.put("documents", documents);

         HttpUtil.post("/api/v1/mm/va/apply/financial/corporate", "", JSONObject.toJSONString(req));
    }

    /**
     * 第3步：提交 VIRTUAL ASSET CLIENT QUESTIONNAIRE（个人）
     * 必须先执行同币种的 postApplyVaRetailBasic 和 postApplyVaRetailFinancial
     */
    @Test
    public void postApplyVaRetailQuestionnaire() throws Exception {
        Map<String, Object> req = new HashMap<>();
        req.put("currency", "EGP");
        req.put("questionnaire", buildQuestionnaire("John Doe", "John Doe / self"));

        HttpUtil.post("/api/v1/mm/va/apply/questionnaire/individual", "", JSONObject.toJSONString(req));
    }

    /**
     * 第3步：提交 VIRTUAL ASSET CLIENT QUESTIONNAIRE（企业）
     * 企业回答企业及其投资决策人的情况，由授权签署人确认声明
     * 必须先执行同币种的 postApplyVaCorporateBasic 和 postApplyVaCorporateFinancial
     */
    @Test
    public void postApplyVaCorporateQuestionnaire() throws Exception {
        Map<String, Object> req = new HashMap<>();
        req.put("currency", "MAD");
        req.put("questionnaire", buildQuestionnaire(
                "ACME Trading Pte. Ltd.", "Jane Smith / authorised signatory"));

        HttpUtil.post("/api/v1/mm/va/apply/questionnaire/corporate", "", JSONObject.toJSONString(req));
    }

    /**
     * 查询虚拟账户申请/账户列表（轮询审核结果）
     * created_and_assigned: 0-待审核 1-已通过(已分配 virtual_acct_no) 2-已拒绝 3-创建失败
     * mail / currency / client_type(retail/corporate) 均可选
     */
    @Test
    public void getVaList() throws Exception {
        HttpUtil.get("/api/v1/mm/va/list", "currency=MAD");
        // HttpUtil.get("/api/v1/mm/va/list", "currency=USD");
    }

    private Map<String, Object> buildQuestionnaire(String fullLegalName, String printedNameAndRole) {
        Map<String, Object> questionnaire = new HashMap<>();
        questionnaire.put("full_legal_name", fullLegalName);
        questionnaire.put("client_application_reference", "APP-2026-001");
        questionnaire.put("investment_objectives", Arrays.asList("A", "C"));
        questionnaire.put("intended_use_and_planned_investment",
                "Long-term diversified investment, approximately HKD 100,000");
        questionnaire.put("expected_holding_period", Collections.singletonList("C"));
        questionnaire.put("funds_needed_within_dec_months", "NO");
        questionnaire.put("annual_income_or_cash_inflow", "HKD 500,000");
        questionnaire.put("net_worth", "HKD 2,000,000");
        questionnaire.put("liquid_assets", "HKD 800,000");
        questionnaire.put("major_debts_or_upcoming_commitments", "None");
        questionnaire.put("current_va_holdings", "None");
        questionnaire.put("stablecoins_included", "None");
        questionnaire.put("investment_experience", "Stocks, 5 years, monthly");
        questionnaire.put("market_drop_response", Collections.singletonList("C"));
        questionnaire.put("loss_capacity", Collections.singletonList("B"));
        questionnaire.put("loss_capacity_details", "Essential expenses are covered separately");
        questionnaire.put("knowledge_price_risk", "A");
        questionnaire.put("knowledge_wrong_address", "C");
        questionnaire.put("knowledge_liquidity_risk", "B");
        questionnaire.put("knowledge_investor_compensation", "C");
        questionnaire.put("knowledge_platform_outage", "A");
        questionnaire.put("va_trading_experience", "None");
        questionnaire.put("va_courses_or_training", "None");
        questionnaire.put("va_related_work", "None");
        questionnaire.put("supporting_document1", buildDocument("OTHER", base64img));
        questionnaire.put("supporting_document2", null);
        questionnaire.put("declaration_confirmed", true);
        questionnaire.put("signature", fullLegalName);
        questionnaire.put("declaration_date", "10/12/2026");
        questionnaire.put("printed_name_and_role", printedNameAndRole);
        return questionnaire;
    }

    /**
     * 构建 KYC 文件对象；file_url 与 file_base64 二选一（都为空会报错）
     * file_name 由服务端生成，无需传
     */
    private Map<String, Object> buildDocument(String docType, String fileBase64) {
        Map<String, Object> doc = new HashMap<>();
        doc.put("doc_type", docType);
        doc.put("file_base64", fileBase64);
//         doc.put("file_url", "https://storage-sandbox.railone.io/railone_kyc_231_poa_20260625092357_o2y.png");
        return doc;
    }
}
