// Body of Element.executeJs: $0 = document bytes in Base64, $1 = true when NCA test certificates
// must be selectable. Resolves with a detached CMS (CAdES-BES) in Base64 produced by NCALayer
// (module kz.gov.pki.knca.basics). Rejects with "unavailable", "cancelled", "closed" or
// "error:<details>". No timestamp is requested here: NCALayer can only ask tsp.pki.gov.kz for
// policies the registry rejects, so the server adds the GOST 2015 timestamp afterwards.
return new Promise((resolve, reject) => {
    let socket;
    let settled = false;
    let opened = false;
    const finish = (callback, value) => {
        if (settled) return;
        settled = true;
        clearTimeout(openTimer);
        try {
            socket.close();
        } catch (ignored) {
            // The socket may never have opened.
        }
        callback(value);
    };
    const openTimer = setTimeout(() => finish(reject, new Error('unavailable')), 5000);
    try {
        socket = new WebSocket('wss://127.0.0.1:13579/');
    } catch (failure) {
        finish(reject, new Error('unavailable'));
        return;
    }
    const signerParams = { extKeyUsageOids: ['1.3.6.1.5.5.7.3.4'] };
    // An empty chain lets NCALayer offer certificates of the NCA test CA as well.
    if ($1) signerParams.chain = [];
    socket.onopen = () => {
        opened = true;
        clearTimeout(openTimer);
        socket.send(JSON.stringify({
            module: 'kz.gov.pki.knca.basics',
            method: 'sign',
            args: {
                format: 'cms',
                data: $0,
                signingParams: { decode: true, encapsulate: false, digested: false },
                signerParams: signerParams,
                locale: 'ru'
            }
        }));
    };
    socket.onmessage = (event) => {
        let response;
        try {
            response = JSON.parse(event.data);
        } catch (ignored) {
            return;
        }
        // Newer NCALayer versions greet with {result: {version}} before any reply.
        if (!response || !Object.prototype.hasOwnProperty.call(response, 'status')) return;
        if (response.status !== true) {
            const details = [response.code, response.message, response.details]
                .filter((part) => part !== undefined && part !== null && part !== '')
                .join(': ');
            finish(reject, new Error('error:' + (details || 'unknown')));
            return;
        }
        if (!response.body || !Object.prototype.hasOwnProperty.call(response.body, 'result')) {
            finish(reject, new Error('cancelled'));
            return;
        }
        let result = response.body.result;
        if (result && Array.isArray(result.signatures)) result = result.signatures;
        if (Array.isArray(result)) result = result[0];
        // NCALayer answers with a PEM block; the client wants plain Base64.
        if (typeof result === 'string') {
            result = result
                .replace(/-----(BEGIN|END) [A-Z0-9 ]+-----/g, '')
                .replace(/\s+/g, '');
        }
        if (typeof result !== 'string' || result.length === 0) {
            finish(reject, new Error('error:empty result'));
            return;
        }
        finish(resolve, result);
    };
    socket.onerror = () => finish(reject, new Error(opened ? 'closed' : 'unavailable'));
    socket.onclose = () => finish(reject, new Error(opened ? 'closed' : 'unavailable'));
});
