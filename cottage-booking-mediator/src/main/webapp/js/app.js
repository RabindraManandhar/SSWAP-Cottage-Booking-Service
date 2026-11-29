'use strict';

(() => {
    const form = document.getElementById('search-form');
    const searchButton = document.getElementById('search-button');
    const buttonLabel = searchButton.querySelector('.button-label');
    const statusMessage = document.getElementById('status-message');
    const resultsSection = document.getElementById('results-section');
    const resultCount = document.getElementById('result-count');
    const resultSummary = document.getElementById('result-summary');
    const suggestionsList = document.getElementById('suggestions-list');

    function setStatus(message, isError = false) {
        statusMessage.textContent = message;
        statusMessage.classList.toggle('error', isError);
        statusMessage.hidden = !message;
        statusMessage.setAttribute('role', isError ? 'alert' : 'status');
    }

    function appendDetail(container, label, value) {
        const item = document.createElement('div');
        item.className = 'detail-item';
        const labelNode = document.createElement('span');
        labelNode.textContent = label;
        const valueNode = document.createElement('strong');
        valueNode.textContent = value;
        item.append(labelNode, valueNode);
        container.append(item);
    }

    function safeHttpUrl(value) {
        if (typeof value !== 'string' || value.trim() === '') return null;
        try {
            const url = new URL(value);
            return url.protocol === 'http:' || url.protocol === 'https:' ? url.href : null;
        } catch (_error) {
            return null;
        }
    }

    function createSuggestionCard(suggestion) {
        const card = document.createElement('article');
        card.className = 'suggestion-card';

        const imageUrl = safeHttpUrl(suggestion.cottageImage);
        if (imageUrl) {
            const imageWrap = document.createElement('div');
            imageWrap.className = 'cottage-image-wrap';
            const image = document.createElement('img');
            image.className = 'cottage-image';
            image.src = imageUrl;
            image.alt = `Cottage at ${suggestion.cottageAddress || 'the suggested address'}`;
            image.loading = 'lazy';
            image.addEventListener('error', () => imageWrap.remove(), { once: true });
            imageWrap.append(image);
            card.append(imageWrap);
        }

        const content = document.createElement('div');
        content.className = 'suggestion-content';

        const topline = document.createElement('div');
        topline.className = 'suggestion-topline';
        const bookingNumber = document.createElement('span');
        bookingNumber.className = 'booking-number';
        bookingNumber.textContent = suggestion.bookingNumber || 'Booking suggestion';
        const booker = document.createElement('span');
        booker.className = 'booker-name';
        booker.textContent = suggestion.bookerName ? `For ${suggestion.bookerName}` : '';
        topline.append(bookingNumber, booker);

        const address = document.createElement('h3');
        address.textContent = suggestion.cottageAddress || 'Cottage address not provided';

        const period = document.createElement('p');
        period.className = 'booking-period';
        const periodLabel = document.createElement('span');
        periodLabel.textContent = 'Suggested booking period';
        const periodValue = document.createElement('strong');
        periodValue.textContent = `${suggestion.bookingStart || '—'} – ${suggestion.bookingEnd || '—'}`;
        period.append(periodLabel, periodValue);

        const details = document.createElement('div');
        details.className = 'details-grid';
        appendDetail(details, 'Capacity', `${suggestion.actualCapacity} people`);
        appendDetail(details, 'Bedrooms', String(suggestion.actualBedrooms));
        appendDetail(details, 'Distance from lake', `${suggestion.actualDistanceFromLake} m`);
        appendDetail(details, 'Nearest city', suggestion.nearestCityName || '—');
        appendDetail(details, 'Distance to city', `${suggestion.actualDistanceToCity} km`);

        content.append(topline, address, period, details);

        const cottageUrl = safeHttpUrl(suggestion.suggestedCottage);
        if (cottageUrl) {
            const link = document.createElement('a');
            link.className = 'cottage-link';
            link.href = cottageUrl;
            link.target = '_blank';
            link.rel = 'noopener noreferrer';
            link.textContent = 'Open cottage resource ↗';
            content.append(link);
        }

        card.append(content);
        return card;
    }

    function renderSuggestions(data) {
        suggestionsList.replaceChildren();
        const suggestions = Array.isArray(data.suggestions) ? data.suggestions : [];
        resultCount.textContent = `${suggestions.length} ${suggestions.length === 1 ? 'match' : 'matches'}`;
        resultSummary.textContent = `Response received from ${data.serviceUrl || 'the remote SSWAP service'}.`;

        if (suggestions.length === 0) {
            const empty = document.createElement('div');
            empty.className = 'empty-results';
            empty.textContent = 'No cottages matched these requirements. Try adjusting the capacity, distances, dates, or start-date shift.';
            suggestionsList.append(empty);
        } else {
            const fragment = document.createDocumentFragment();
            suggestions.forEach((suggestion) => fragment.append(createSuggestionCard(suggestion)));
            suggestionsList.append(fragment);
        }
        resultsSection.hidden = false;
    }

    form.addEventListener('submit', async (event) => {
        event.preventDefault();
        if (!form.reportValidity()) return;

        setStatus('Contacting the SSWAP service… The Mediator is retrieving the RDG, submitting the RIG, and waiting for the RRG.');
        resultsSection.hidden = true;
        suggestionsList.replaceChildren();
        searchButton.disabled = true;
        buttonLabel.textContent = 'Searching…';

        try {
            const response = await fetch(form.action, {
                method: 'POST',
                headers: { 'Content-Type': 'application/x-www-form-urlencoded;charset=UTF-8' },
                body: new URLSearchParams(new FormData(form)),
                credentials: 'same-origin'
            });

            const responseText = await response.text();
            let data;
            try {
                data = JSON.parse(responseText);
            } catch (_error) {
                throw new Error(`The Mediator returned an unexpected response (HTTP ${response.status}).`);
            }

            if (!response.ok || data.success !== true) {
                throw new Error(data.error || `The search failed (HTTP ${response.status}).`);
            }

            renderSuggestions(data);
            setStatus(`Search completed. The Mediator received ${data.count} suggestion${data.count === 1 ? '' : 's'}.`);
            resultsSection.scrollIntoView({ behavior: 'smooth', block: 'start' });
        } catch (error) {
            setStatus(error instanceof Error ? error.message : 'The search could not be completed.', true);
        } finally {
            searchButton.disabled = false;
            buttonLabel.textContent = 'Search cottages';
        }
    });

    form.addEventListener('reset', () => {
        setStatus('');
        resultsSection.hidden = true;
        suggestionsList.replaceChildren();
    });
})();
