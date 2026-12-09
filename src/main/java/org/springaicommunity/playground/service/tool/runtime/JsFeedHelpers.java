/*
 * Copyright © 2025 Jemin Huh (hjm1980@gmail.com)
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.springaicommunity.playground.service.tool.runtime;

import com.rometools.rome.feed.synd.SyndContent;
import com.rometools.rome.feed.synd.SyndEntry;
import com.rometools.rome.feed.synd.SyndFeed;
import com.rometools.rome.io.FeedException;
import com.rometools.rome.io.SyndFeedInput;
import org.graalvm.polyglot.Value;

import java.io.StringReader;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

final class JsFeedHelpers {

    static final int MAX_FEED_CHARS = 5_000_000;
    static final int MAX_ITEMS = 500;

    private static final String FEED = "safety.parser.feed";

    private JsFeedHelpers() {}

    static Object parseFeed(Value[] args) {
        String xml = HostHelperSupport.requireString(args, 0, FEED, "xmlText", MAX_FEED_CHARS);
        SyndFeedInput input = new SyndFeedInput(false, Locale.US);
        input.setAllowDoctypes(false);
        input.setXmlHealerOn(true);
        SyndFeed feed;
        try {
            feed = input.build(new StringReader(xml));
        } catch (FeedException | IllegalArgumentException e) {
            throw HostHelperSupport.failure(FEED, "parse-failed",
                    "not a readable RSS or Atom feed: " + e.getMessage(), e);
        }
        return HostHelperSupport.toGuest(feedTree(feed));
    }

    private static Map<String, Object> feedTree(SyndFeed feed) {
        Map<String, Object> tree = new LinkedHashMap<>();
        tree.put("type", feed.getFeedType());
        tree.put("title", trimmed(feed.getTitle()));
        tree.put("link", feed.getLink());
        tree.put("description", trimmed(feed.getDescription()));
        tree.put("updated", iso(feed.getPublishedDate()));
        List<Object> items = new ArrayList<>();
        List<SyndEntry> entries = feed.getEntries();
        for (SyndEntry entry : entries.subList(0, Math.min(entries.size(), MAX_ITEMS))) {
            items.add(itemTree(entry));
        }
        tree.put("items", items);
        tree.put("truncated", entries.size() > MAX_ITEMS);
        return tree;
    }

    private static Map<String, Object> itemTree(SyndEntry entry) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("title", trimmed(entry.getTitle()));
        item.put("link", entry.getLink());
        item.put("published",
                iso(entry.getPublishedDate() != null ? entry.getPublishedDate() : entry.getUpdatedDate()));
        item.put("summary", summary(entry));
        item.put("author", trimmed(entry.getAuthor()));
        return item;
    }

    private static String summary(SyndEntry entry) {
        SyndContent description = entry.getDescription();
        if (description != null && description.getValue() != null && !description.getValue().isBlank()) {
            return description.getValue().trim();
        }
        List<SyndContent> contents = entry.getContents();
        if (contents != null && !contents.isEmpty() && contents.get(0).getValue() != null) {
            return contents.get(0).getValue().trim();
        }
        return null;
    }

    private static String iso(Date date) {
        return date == null ? null : date.toInstant().toString();
    }

    private static String trimmed(String text) {
        return text == null || text.isBlank() ? null : text.trim();
    }
}
