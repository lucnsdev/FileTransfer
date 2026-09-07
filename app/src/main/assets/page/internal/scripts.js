//var clipboardText; // The Server.java already insert this variable.
var bytesUploaded = 0;
var queue = [];
var closed = false;
var filesToSend = 0;
var sent = 0;
var lastDrop = 0;
var selectedFile = '';

window.onload = function () {
    var path = window.location.pathname;
    var buttonBack = document.getElementById("button_back");
    buttonBack.style.visibility = path == "/" ? "hidden" : "visible";
    buttonBack.addEventListener('click', function (e) {
        var path = window.location.pathname + window.location.search;
        if (!path.includes("/"))
            return;
        path = path.substring(0, path.lastIndexOf("/"));
        if (path.endsWith("="))
            path = "/";
        window.location.href = path;
    });
    var spanClipboard = document.getElementById("span_clipboard");
    spanClipboard.addEventListener("click", function () {
        copyClipboard();
    });
    document.addEventListener("click", function (e) {
        const contextMenu = document.getElementById("context_menu");
        if (contextMenu && !contextMenu.contains(e.target)) {
            contextMenu.style.display = "none";
        }
    });
    document.getElementById("button_close").addEventListener("click", function () {
        closed = true;
        document.getElementById('span_file_title').textContent = "Closing...";
        var xhr = new XMLHttpRequest();
        xhr.open("GET", "/content?action=close", true);
        xhr.onreadystatechange = function () {
            if (xhr.readyState === 4 && xhr.status === 200) {
                // window.close(); // not work
                window.location.href = "https://www.google.com/";
            }
        };
        xhr.send(null);
    });

    document.addEventListener('keydown', function(event) {
        if (event.key === 'Escape') {
            document.getElementById('span_file_title').textContent = "Arraste arquivos e solte abaixo, para enviar.";
            document.getElementById("context_menu").style.display = "none";
        }
    });
    var divRoot = document.getElementById('div_root');
    divRoot.addEventListener('mouseleave', () => {
        document.getElementById('span_file_title').textContent = "Arraste arquivos e solte abaixo, para enviar.";
    });
    divRoot.addEventListener('dragover', (event) => {
        event.preventDefault();
        console.log('dragover');
    });
    divRoot.addEventListener('dragenter', (event) => {
        console.log('dragenter');
        document.getElementById('span_file_title').textContent = "Solte para enviar.";
    });
    divRoot.addEventListener('drop', (event) => {
        event.preventDefault();
        currentTime = performance.now();
        if (currentTime - lastDrop < 1000) return;
        lastDrop = currentTime;
        if (event.dataTransfer.items) {
            filesToSend = event.dataTransfer.items.length;
            sent = 0;
            [...event.dataTransfer.items].forEach((item, i) => {
                if (item.kind === "file") {
                    const file = item.getAsFile();
                    queue.push(file);
                }
            });
            sendFilesQueue();
        }
    });

	/*
    setTimeout(function() {
        if (!closed) getClipboard();
    }, 5000);
	*/
}

function redirectTo(path) {
    window.location.href = path;
}

function handleAction(action) {
    document.getElementById("context_menu").style.display = "none";
	console.log("action: " + action);
	switch (action) {
		case 'new_tab':
			window.open(selectedFile, '_blank');
			break;
		case 'download':
		var path = selectedFile.substring(0, selectedFile.indexOf('=') + 1) + "download" + selectedFile.substring(selectedFile.indexOf('&'));
			window.open(path, '_blank');
			break;
		case 'delete':
			onDeleteClick(null, selectedFile.substring(selectedFile.lastIndexOf('/') + 1));
			break;
	}
}

function onRightClick(e, filePath) {
    e.preventDefault();
    e.stopPropagation();
	selectedFile = filePath;
    const posX = e.clientX;
    const posY = e.clientY;
    const contextMenu = document.getElementById("context_menu");
    contextMenu.style.display = "block";
    contextMenu.style.left = posX + "px";
    contextMenu.style.top = posY + "px";
}

function onDeleteClick(e, fileName) {
    if (e != null) e.stopImmediatePropagation();

    var path = window.location.pathname + window.location.search;

    const textTitle = document.getElementById("span_title_dialog");
    const dialog = document.getElementById('custom_dialog');
    textTitle.textContent = "Delete " + fileName + "?";
    const positiveButton = document.getElementById("positive_button");
    const negativeButton = document.getElementById("negative_button");
    negativeButton.addEventListener('click', function (e) {
        e.stopImmediatePropagation();
        dialog.close();
    });
    positiveButton.addEventListener('click', function (e) {
        e.stopImmediatePropagation();
        //dialog.close();
        textTitle.textContent = "Deleting " + fileName + "...";
        positiveButton.disabled = true;
        negativeButton.disabled = true;

        var xhr = new XMLHttpRequest();
        xhr.open("GET", "/content?action=delete&path=" + path + "/" + fileName, true);
        xhr.onreadystatechange = function () {
            if (xhr.readyState === 4 && xhr.status === 200) {
                window.location.reload();
            }
        };
        xhr.send(null);
    });
    dialog.showModal();
}

function getClipboard() { // Android 10 os above security privacy prevents read clipboard on background!
    var xhr = new XMLHttpRequest();
    xhr.onload = function () {
        if (xhr.readyState === 4 && xhr.status === 200) {
            clipboardText = this.responseText == null ? '' : this.responseText;
            //document.getElementById("span_clipboard").style.visibility = this.responseText == '' ? "hidden" : "visible";
            setTimeout(function () {
                if (!closed)
                    getClipboard();
            }, 2500);
        }
    };
    xhr.onerror = function () {
        setTimeout(function () {
            if (!closed)
                getClipboard();
        }, 2500);
    };
    xhr.open("GET", "/content?action=clipboard");
    xhr.send(null);
}

function copyClipboard() {
    if (clipboardText == null) {
        console.log("clipboardText is null");
        return;
    }
    if (clipboardText.startsWith("http") || clipboardText.startsWith("https")) {
        //var win = window.open(clipboardText, '_blank');
        //win.focus();
        const link = document.createElement('a');
        link.href = clipboardText;
        link.target = '_blank';
        link.rel = 'noopener noreferrer'; // Security best practice
        link.click();
    } else if (document.queryCommandSupported && document.queryCommandSupported("copy")) {
        var textarea = document.createElement("textarea");
        textarea.textContent = clipboardText;
        textarea.style.position = "fixed";
        document.body.appendChild(textarea);
        textarea.select();
        try {
            return document.execCommand("copy");
        } catch (ex) {
            console.warn("Copy to clipboard failed.", ex);
        } finally {
            document.body.removeChild(textarea);
        }
    }
}

function sendFilesQueue() {
    //console.log("Sent " + sent + "/" + filesToSend);
    if (queue.length > 0) {
        var file = queue.shift();
        document.getElementById('span_file_title').textContent = "Enviado " + sent + "/" + filesToSend;
        sendFile(file);
    } else {
        updateProgress(0);
        document.getElementById('span_file_title').textContent = "Arquivo enviado.";
        setTimeout(function () {
            window.location.reload();
        }, 500);
    }
}

function sendFile(file) {
    //console.log('sendFile ' + file.name);
    updateProgress(0);
    var formData = new FormData();
    formData.set("file", file);

    var xhr = new XMLHttpRequest();
    xhr.open("POST", "", true);
    xhr.setRequestHeader('X-File-Name', encodeURIComponent(file.name));
    xhr.setRequestHeader("X-File-Length", file.size);
    xhr.setRequestHeader("X-Last-Modified", file.lastModified);
    xhr.onreadystatechange = function () {
        if (xhr.readyState === 4 && xhr.status === 200) {
            sent++;
            updateProgress(100);
            setTimeout(function () {
                if (!closed)
                    sendFilesQueue();
            }, 100);
        }
    };
    xhr.upload.addEventListener("progress", function (e) {
        //console.log("progress");
        //console.log(100 / (e.total / e.loaded));
        //console.log(e.total);
        //console.log(e.loaded);
        //console.log(hfs(e.loaded) + "/" + hfs(e.total));
        updateProgress(100 / (e.total / e.loaded));
    }, false);
    xhr.onerror = function () {
        setTimeout(function () {
            updateProgress(0);
            console.log("Fail send file: " + file.name + " - Retrying in 1s.");
            if (!closed)
                sendFile(file);
        }, 1000);
    };
    xhr.send(formData);
}

function updateProgress(progress) {
    //console.log("progress " + progress);
    document.getElementById("progress_bar").setAttribute("style", "width:" + progress + "%;");
}

function hfs(bytes, dp = 2) {
    if (Math.abs(bytes) < 1024) {
        return bytes + ' B';
    }

    const units = ['kB', 'MB', 'GB', 'TB', 'PB', 'EB', 'ZB', 'YB'];
    let u = -1;
    const r = 10 ** dp;

    do {
        bytes /= 1024;
        ++u;
    } while (Math.round(Math.abs(bytes) * r) / r >= 1024 && u < units.length - 1);

    return bytes.toFixed(dp) + ' ' + units[u];
}

// Developed by @lucns
