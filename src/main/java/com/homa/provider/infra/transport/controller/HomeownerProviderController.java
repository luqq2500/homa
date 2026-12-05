package com.homa.provider.infra.transport.controller;

import com.homa.provider.usecase.dto.FindProvidersRequest;
import com.homa.provider.usecase.dto.FindProvidersResponse;
import com.homa.provider.usecase.dto.ProviderPageResponse;
import com.homa.provider.usecase.dto.ViewProviderPageRequest;
import com.homa.provider.usecase.port.in.ProviderFinder;
import com.homa.provider.usecase.port.in.ProviderPageViewer;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** What a homeowner sees of providers: the ones that serve their city, and a provider's page. */
@RestController
@RequestMapping("/providers")
public class HomeownerProviderController {

    private final ProviderFinder finder;
    private final ProviderPageViewer pages;

    public HomeownerProviderController(ProviderFinder finder, ProviderPageViewer pages) {
        this.finder = finder;
        this.pages = pages;
    }

    @GetMapping
    public FindProvidersResponse find(@RequestParam("city") String city) {
        return finder.find(new FindProvidersRequest(city));
    }

    @GetMapping("/{providerId}")
    public ProviderPageResponse page(@PathVariable("providerId") String providerId) {
        return pages.view(new ViewProviderPageRequest(providerId));
    }
}
