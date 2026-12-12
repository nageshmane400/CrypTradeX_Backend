package com.trading.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.trading.modal.CoinDTO;
import com.trading.response.ApiResponse;
import com.trading.response.FunctionResponse;
import org.json.JSONArray;
import org.json.JSONObject;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

@Service
public class ChatBotServiceImpl implements ChatBotService{

    private static final String AI_STUDIO_MODEL_URL =
            "https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash-lite:generateContent";

    @Value("${gemini.api.key}")
    private String API_KEY;

    @Value("${coingecko.api.key:}")
    private String coinGeckoApiKey;

    @Autowired
    private ObjectMapper objectMapper;

    private String cleanApiKey() {
        if (API_KEY == null) {
            return "";
        }
        return API_KEY.trim().replaceAll("^\"|\"$", "");
    }

    private ResponseEntity<String> callGemini(JSONObject requestBody) {
        String key = cleanApiKey();

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("x-goog-api-key", key);

        RestTemplate restTemplate = new RestTemplate();
        return restTemplate.postForEntity(AI_STUDIO_MODEL_URL, new HttpEntity<>(requestBody.toString(), headers), String.class);
    }

    private double convertToDouble(Object value) {
        if (value == null) {
            return 0.0;
        }
        if (value instanceof Number) {
            return ((Number) value).doubleValue();
        }
        throw new IllegalArgumentException("Unsupported data type: " + value.getClass().getName());
    }

    @SuppressWarnings("unchecked")
    public CoinDTO makeApiRequest(String currencyName) {
        String url = "https://api.coingecko.com/api/v3/coins/" + currencyName.toLowerCase();

        RestTemplate restTemplate = new RestTemplate();
        HttpHeaders headers = new HttpHeaders();
        if (coinGeckoApiKey != null && !coinGeckoApiKey.isBlank()) {
            headers.set("x-cg-demo-api-key", coinGeckoApiKey.trim());
        }
        HttpEntity<String> entity = new HttpEntity<>(headers);

        ResponseEntity<Map> responseEntity = restTemplate.exchange(url, HttpMethod.GET, entity, Map.class);
        Map<String, Object> responseBody = responseEntity.getBody();
        if (responseBody != null) {
            Map<String, Object> image = (Map<String, Object>) responseBody.get("image");
            Map<String, Object> marketData = (Map<String, Object>) responseBody.get("market_data");

            CoinDTO coinInfo = new CoinDTO();
            coinInfo.setId((String) responseBody.get("id"));
            coinInfo.setSymbol((String) responseBody.get("symbol"));
            coinInfo.setName((String) responseBody.get("name"));
            if (image != null) {
                coinInfo.setImage((String) image.get("large"));
            }

            if (marketData != null) {
                Map<String, Object> currentPrice = (Map<String, Object>) marketData.get("current_price");
                Map<String, Object> marketCap = (Map<String, Object>) marketData.get("market_cap");
                Map<String, Object> totalVolume = (Map<String, Object>) marketData.get("total_volume");
                Map<String, Object> high24h = (Map<String, Object>) marketData.get("high_24h");
                Map<String, Object> low24h = (Map<String, Object>) marketData.get("low_24h");

                coinInfo.setCurrentPrice(currentPrice != null ? convertToDouble(currentPrice.get("usd")) : 0.0);
                coinInfo.setMarketCap(marketCap != null ? convertToDouble(marketCap.get("usd")) : 0.0);
                Object rank = responseBody.get("market_cap_rank");
                coinInfo.setMarketCapRank(rank instanceof Number ? ((Number) rank).intValue() : 0);
                coinInfo.setTotalVolume(totalVolume != null ? convertToDouble(totalVolume.get("usd")) : 0.0);
                coinInfo.setHigh24h(high24h != null ? convertToDouble(high24h.get("usd")) : 0.0);
                coinInfo.setLow24h(low24h != null ? convertToDouble(low24h.get("usd")) : 0.0);
                coinInfo.setPriceChange24h(convertToDouble(marketData.get("price_change_24h")));
                coinInfo.setPriceChangePercentage24h(convertToDouble(marketData.get("price_change_percentage_24h")));
                coinInfo.setMarketCapChange24h(convertToDouble(marketData.get("market_cap_change_24h")));
                coinInfo.setMarketCapChangePercentage24h(convertToDouble(marketData.get("market_cap_change_percentage_24h")));
                coinInfo.setCirculatingSupply(convertToDouble(marketData.get("circulating_supply")));
                coinInfo.setTotalSupply(convertToDouble(marketData.get("total_supply")));
            }

            return coinInfo;
        }
        return null;
    }

    private JSONArray buildCoinToolsDeclaration() {
        JSONObject currencyNameProp = new JSONObject()
                .put("type", "STRING")
                .put("description", "The CoinGecko currency id (lowercase, e.g., bitcoin, ethereum, solana).");
        JSONObject currencyDataProp = new JSONObject()
                .put("type", "STRING")
                .put("description", "Requested coin fields such as current_price, market_cap, market_cap_rank, total_volume, high_24h, low_24h.");

        JSONObject parameters = new JSONObject()
                .put("type", "OBJECT")
                .put("properties", new JSONObject()
                        .put("currencyName", currencyNameProp)
                        .put("currencyData", currencyDataProp))
                .put("required", new JSONArray().put("currencyName").put("currencyData"));

        JSONObject functionDecl = new JSONObject()
                .put("name", "getCoinDetails")
                .put("description", "Get live cryptocurrency market details from CoinGecko by currency id.")
                .put("parameters", parameters);

        return new JSONArray().put(
                new JSONObject().put("functionDeclarations", new JSONArray().put(functionDecl))
        );
    }

    public FunctionResponse getFunctionResponse(String prompt) {
        JSONObject requestBody = new JSONObject()
                .put("contents", new JSONArray().put(
                        new JSONObject()
                                .put("role", "user")
                                .put("parts", new JSONArray().put(
                                        new JSONObject().put("text", prompt)
                                ))
                ))
                .put("tools", buildCoinToolsDeclaration());

        ResponseEntity<String> response = callGemini(requestBody);

        try {
            JsonNode root = objectMapper.readTree(response.getBody());
            JsonNode parts = root.path("candidates").path(0).path("content").path("parts");
            StringBuilder textFallback = new StringBuilder();
            for (JsonNode part : parts) {
                JsonNode fnCall = part.path("functionCall");
                if (!fnCall.isMissingNode() && !fnCall.isNull()) {
                    FunctionResponse res = new FunctionResponse();
                    res.setFunctionName(fnCall.path("name").asText());
                    res.setCurrencyName(fnCall.path("args").path("currencyName").asText());
                    res.setCurrencyData(fnCall.path("args").path("currencyData").asText());
                    return res;
                }
                if (part.hasNonNull("text")) {
                    textFallback.append(part.get("text").asText());
                }
            }
            FunctionResponse fallback = new FunctionResponse();
            fallback.setFunctionName("directText");
            fallback.setCurrencyData(textFallback.toString());
            return fallback;
        } catch (Exception e) {
            throw new RuntimeException("Failed to parse Gemini response", e);
        }
    }

    @Override
    public ApiResponse getCoinDetails(String prompt) {
        JSONObject firstRequestBody = new JSONObject()
                .put("contents", new JSONArray().put(
                        new JSONObject()
                                .put("role", "user")
                                .put("parts", new JSONArray().put(
                                        new JSONObject().put("text", prompt)
                                ))
                ))
                .put("tools", buildCoinToolsDeclaration());

        ResponseEntity<String> firstResponse = callGemini(firstRequestBody);

        try {
            JSONObject firstJson = new JSONObject(firstResponse.getBody());
            JSONObject modelContent = firstJson.getJSONArray("candidates")
                    .getJSONObject(0)
                    .getJSONObject("content");
            JSONArray parts = modelContent.getJSONArray("parts");

            JSONObject fnCall = null;
            StringBuilder directText = new StringBuilder();
            for (int i = 0; i < parts.length(); i++) {
                JSONObject part = parts.getJSONObject(i);
                if (part.has("functionCall")) {
                    fnCall = part.getJSONObject("functionCall");
                    break;
                }
                if (part.has("text")) {
                    directText.append(part.getString("text"));
                }
            }

            if (fnCall == null) {
                ApiResponse directAns = new ApiResponse();
                directAns.setMessage(directText.toString());
                return directAns;
            }

            String currencyName = fnCall.getJSONObject("args").optString("currencyName", "bitcoin");
            CoinDTO coinInfo = makeApiRequest(currencyName);
            if (coinInfo == null) {
                ApiResponse notFound = new ApiResponse();
                notFound.setMessage("Could not retrieve details for " + currencyName);
                return notFound;
            }

            JSONObject userTurn = new JSONObject()
                    .put("role", "user")
                    .put("parts", new JSONArray().put(new JSONObject().put("text", prompt)));

            JSONObject functionTurn = new JSONObject()
                    .put("role", "function")
                    .put("parts", new JSONArray().put(
                            new JSONObject().put("functionResponse", new JSONObject()
                                    .put("name", fnCall.getString("name"))
                                    .put("response", new JSONObject()
                                            .put("name", fnCall.getString("name"))
                                            .put("content", new JSONObject(coinInfo.toString()))))
                    ));

            JSONObject body = new JSONObject()
                    .put("contents", new JSONArray().put(userTurn).put(modelContent).put(functionTurn))
                    .put("tools", buildCoinToolsDeclaration());

            ResponseEntity<String> response = callGemini(body);
            JsonNode root = objectMapper.readTree(response.getBody());
            JsonNode finalParts = root.path("candidates").path(0).path("content").path("parts");
            StringBuilder finalText = new StringBuilder();
            for (JsonNode part : finalParts) {
                if (part.hasNonNull("text")) {
                    finalText.append(part.get("text").asText());
                }
            }
            ApiResponse ans = new ApiResponse();
            ans.setMessage(finalText.toString());
            return ans;
        } catch (Exception e) {
            throw new RuntimeException("Failed to parse Gemini response: " + e.getMessage(), e);
        }
    }

    @Override
    public CoinDTO getCoinByName(String coinName) {
        return this.makeApiRequest(coinName);
    }

    @Override
    public String simpleChat(String prompt) {
        JSONObject requestBody = new JSONObject()
                .put("contents", new JSONArray().put(
                        new JSONObject()
                                .put("role", "user")
                                .put("parts", new JSONArray().put(
                                        new JSONObject().put("text", prompt)
                                ))
                ));

        ResponseEntity<String> response = callGemini(requestBody);
        return response.getBody();
    }
}
